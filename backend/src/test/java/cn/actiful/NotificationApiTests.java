package cn.actiful;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
    "actiful.avatar-directory=${java.io.tmpdir}/actiful-notification-test-avatars",
    // 后台扫描会干扰断言，测试里手动调用 sendScheduledReminders()
    "actiful.notification-sweep-initial-delay-ms=3600000",
    "actiful.notification-sweep-interval-ms=3600000",
    "spring.datasource.url=jdbc:h2:mem:notification-test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
    "spring.datasource.driver-class-name=org.h2.Driver"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class NotificationApiTests {
    private static final ZoneId SHANGHAI = NotificationService.SHANGHAI;
    // 与 NotificationService 的展示格式一致（MM-dd HH:mm）
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm");
    private static final LocalDateTime START_9001 = LocalDateTime.now(SHANGHAI).plusHours(2);
    private static final LocalDateTime START_9002 = LocalDateTime.now(SHANGHAI).plusDays(3);

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate db;

    @Autowired
    NotificationService notifications;

    @BeforeEach
    void resetData() {
        db.update("DELETE FROM notifications");
        db.update("DELETE FROM activity_registrations");
        db.update("DELETE FROM activities");
        insertActivity(9001, "测试校园音乐会", 120, START_9001);
        insertActivity(9002, "测试社团开放日", 50, START_9002);
        register(1, 9001);
    }

    private void insertActivity(long id, String title, int capacity, LocalDateTime start) {
        db.update("""
            INSERT INTO activities(
                id,title_font,title,cover_url,category_id,campus,department,location,
                organizer_name,summary,description,registration_start,registration_end,
                start_time,end_time,capacity,publish_status,created_by
            ) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """,
            id, "sans", title, "/images/campus-music-portrait.webp", 104, "普陀校区", "",
            "大学生活动中心", "校学生会", "测试活动简介", "测试活动简介",
            LocalDateTime.now(SHANGHAI).minusHours(1),
            start.minusHours(1),
            start,
            start.plusHours(2),
            capacity, "published", 2);
    }

    private void register(long userId, long activityId) {
        db.update("""
            INSERT INTO activity_registrations
                (user_id,activity_id,registration_status,applicant_name,applicant_email)
            VALUES(?,?,'CONFIRMED','张同学','student1@example.edu.cn')
            """, userId, activityId);
    }

    private MockHttpSession login(long userId) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/dev-login")
                .with(csrf())
                .contentType("application/json")
                .content("{\"userId\":" + userId + "}"))
            .andExpect(status().isOk())
            .andReturn().getRequest().getSession();
    }

    @Test
    void listRequiresLogin() throws Exception {
        mvc.perform(get("/api/me/notifications"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
    }

    @Test
    void sweepSendsDayReminderOnceForActivityStartingWithin24h() throws Exception {
        notifications.sendScheduledReminders();
        notifications.sendScheduledReminders(); // 第二次扫描不应重复推送

        MockHttpSession session = login(1);
        mvc.perform(get("/api/me/notifications").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.unread").value(1))
            .andExpect(jsonPath("$.data.items.length()").value(1))
            .andExpect(jsonPath("$.data.items[0].type").value("REMINDER_DAY"))
            .andExpect(jsonPath("$.data.items[0].activityId").value(9001))
            .andExpect(jsonPath("$.data.items[0].title").value("测试校园音乐会"))
            .andExpect(jsonPath("$.data.items[0].read").value(false))
            .andExpect(jsonPath("$.data.items[0].content").value(
                "你报名的《测试校园音乐会》将于 " + TIME.format(START_9001) + " 开始，记得安排时间参加。"));
    }

    @Test
    void activityStartingWithinOneHourSendsHourReminder() throws Exception {
        db.update("UPDATE activities SET start_time=DATEADD('MINUTE',30,CURRENT_TIMESTAMP) WHERE id=9001");
        notifications.sendScheduledReminders();

        MockHttpSession session = login(1);
        mvc.perform(get("/api/me/notifications").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.unread").value(1))
            .andExpect(jsonPath("$.data.items[0].type").value("REMINDER_HOUR"));
    }

    @Test
    void passedActivitiesAreNotReminded() throws Exception {
        db.update("UPDATE activities SET start_time=DATEADD('MINUTE',-30,CURRENT_TIMESTAMP) WHERE id=9001");
        notifications.sendScheduledReminders();

        MockHttpSession session = login(1);
        mvc.perform(get("/api/me/notifications").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.unread").value(0))
            .andExpect(jsonPath("$.data.items.length()").value(0));
    }

    @Test
    void markingReadAndReadAllUpdateUnreadCount() throws Exception {
        notifications.sendScheduledReminders();
        notifications.notifyRegistration(
            1, 9002, "测试社团开放日", START_9002, LocalDateTime.now(SHANGHAI));
        MockHttpSession session = login(1);

        String list = mvc.perform(get("/api/me/notifications").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.unread").value(2))
            .andReturn().getResponse().getContentAsString();
        Number firstId = com.jayway.jsonpath.JsonPath.read(list, "$.data.items[0].id");

        mvc.perform(post("/api/me/notifications/{id}/read", firstId.longValue()).session(session).with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.unread").value(1));
        mvc.perform(get("/api/me/notifications").session(session))
            .andExpect(jsonPath("$.data.items[0].read").value(true))
            .andExpect(jsonPath("$.data.items[1].read").value(false));

        mvc.perform(post("/api/me/notifications/read-all").session(session).with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.unread").value(0));
        mvc.perform(get("/api/me/notifications").session(session))
            .andExpect(jsonPath("$.data.items[0].read").value(true))
            .andExpect(jsonPath("$.data.items[1].read").value(true));
    }

    @Test
    void registeringSendsRegistrationNotification() throws Exception {
        MockHttpSession session = login(1);
        mvc.perform(post("/api/activities/{id}/registrations", 9002).session(session).with(csrf()))
            .andExpect(status().isOk());

        mvc.perform(get("/api/me/notifications").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.unread").value(1))
            .andExpect(jsonPath("$.data.items[0].type").value("REGISTRATION"))
            .andExpect(jsonPath("$.data.items[0].activityId").value(9002))
            .andExpect(jsonPath("$.data.items[0].content").value(
                "报名成功！《测试社团开放日》将于 " + TIME.format(START_9002) + " 开始，留意日程安排。"));
    }

    @Test
    void remindersAreIsolatedPerUser() throws Exception {
        notifications.sendScheduledReminders(); // 用户 1 的提醒
        register(2, 9001);
        notifications.sendScheduledReminders(); // 用户 2 的提醒；用户 1 的不应重复

        MockHttpSession user1 = login(1);
        mvc.perform(get("/api/me/notifications").session(user1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.unread").value(1));
        MockHttpSession user2 = login(2);
        mvc.perform(get("/api/me/notifications").session(user2))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.unread").value(1))
            .andExpect(jsonPath("$.data.items[0].type").value("REMINDER_DAY"));
    }
}
