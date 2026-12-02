package cn.actiful;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "actiful.avatar-directory=${java.io.tmpdir}/actiful-activity-test-avatars",
    "spring.datasource.url=jdbc:h2:mem:activity-test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
    "spring.datasource.driver-class-name=org.h2.Driver"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class ActivityApiTests {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate db;

    @Autowired
    ObjectMapper mapper;

    @BeforeEach
    void resetData() {
        db.update("DELETE FROM activity_registrations");
        db.update("DELETE FROM activities");
        db.update("""
            INSERT INTO activities(
                id,title_font,title,cover_url,category_id,campus,department,location,
                organizer_name,summary,description,registration_start,registration_end,
                start_time,end_time,capacity,publish_status,created_by
            ) VALUES(
                9001,'serif','测试校园音乐会','/images/campus-music-portrait.webp',104,
                '普陀校区','','大学生活动中心','校学生会','测试活动简介','测试活动简介',
                DATEADD('HOUR',-1,CURRENT_TIMESTAMP),DATEADD('DAY',2,CURRENT_TIMESTAMP),
                DATEADD('DAY',3,CURRENT_TIMESTAMP),DATEADD('HOUR',2,DATEADD('DAY',3,CURRENT_TIMESTAMP)),
                120,'published',2
            )
            """);
        db.update("""
            UPDATE users SET account_status=1,deleted_at=NULL,name=CASE id
                WHEN 1 THEN '张同学' WHEN 2 THEN '李老师' ELSE name END
             WHERE id IN(1,2)
            """);
    }

    @Test
    void publicDiscoveryAndDetailWorkWithoutLogin() throws Exception {
        mvc.perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("OK"));

        mvc.perform(get("/api/activities")
                .queryParam("campus", "普陀校区")
                .queryParam("category", "ART")
                .queryParam("sort", "HOT_DESC")
                .queryParam("page", "1")
                .queryParam("pageSize", "12"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.total").value(1))
            .andExpect(jsonPath("$.data.items[0].id").value(9001))
            .andExpect(jsonPath("$.data.items[0].category").value("ART"))
            .andExpect(jsonPath("$.data.items[0].participantCount").value(0));

        mvc.perform(get("/api/activities/9001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.title").value("测试校园音乐会"))
            .andExpect(jsonPath("$.data.joined").value(false))
            .andExpect(jsonPath("$.data.canRegister").value(false))
            .andExpect(jsonPath("$.data.cannotRegisterReason").value("LOGIN_REQUIRED"));

        mvc.perform(get("/api/activities").queryParam("category", "UNKNOWN"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));
        mvc.perform(get("/api/activities/hot").queryParam("limit", "21"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));
    }

    @Test
    void ownerCanCreateDraftAndPublishOnlyAfterValidation() throws Exception {
        MockHttpSession owner = login(1);
        MockHttpSession other = login(2);

        String response = mvc.perform(post("/api/me/activities")
                .session(owner)
                .with(csrf())
                .contentType("application/json")
                .content("{\"title\":\"尚未完成的草稿\",\"publishStatus\":\"draft\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.publishStatus").value("draft"))
            .andReturn().getResponse().getContentAsString();
        JsonNode created = mapper.readTree(response).path("data");
        String id = created.path("id").asText();

        mvc.perform(get("/api/me/activities/{id}", id).session(other))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("ACTIVITY_NOT_FOUND"));

        mvc.perform(put("/api/me/activities/{id}", id)
                .session(owner)
                .with(csrf())
                .contentType("application/json")
                .content("{\"title\":\"信息不完整\",\"publishStatus\":\"published\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        String publishBody = mapper.writeValueAsString(publishedActivity("已经发布的活动", 30));
        mvc.perform(put("/api/me/activities/{id}", id)
                .session(owner)
                .with(csrf())
                .contentType("application/json")
                .content(publishBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.publishStatus").value("published"))
            .andExpect(jsonPath("$.data.titleFont").value("serif"));

        mvc.perform(get("/api/activities/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.title").value("已经发布的活动"));

        mvc.perform(put("/api/me/activities/{id}", id)
                .session(owner)
                .with(csrf())
                .contentType("application/json")
                .content(publishBody))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("ACTIVITY_NOT_DRAFT"));
    }

    @Test
    void registrationIsProtectedIdempotentAndReleasesCapacityOnCancel() throws Exception {
        MockHttpSession attendee = login(1);

        mvc.perform(post("/api/activities/9001/registrations").session(attendee))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("CSRF_INVALID"));

        mvc.perform(post("/api/activities/9001/registrations").session(attendee).with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.joined").value(true))
            .andExpect(jsonPath("$.data.participantCount").value(1))
            .andExpect(jsonPath("$.data.canCancel").value(true));

        mvc.perform(post("/api/activities/9001/registrations").session(attendee).with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.participantCount").value(1));

        mvc.perform(get("/api/me/activities").session(attendee))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.joined[0].id").value("9001"));

        mvc.perform(delete("/api/activities/9001/registrations/me")
                .session(attendee).with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.joined").value(false))
            .andExpect(jsonPath("$.data.participantCount").value(0));

        mvc.perform(delete("/api/activities/9001/registrations/me")
                .session(attendee).with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.participantCount").value(0));

        mvc.perform(post("/api/activities/9001/registrations")
                .session(login(2)).with(csrf()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("ACTIVITY_CREATOR"));
    }

    private MockHttpSession login(long userId) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/dev-login")
                .with(csrf())
                .contentType("application/json")
                .content("{\"userId\":" + userId + "}"))
            .andExpect(status().isOk())
            .andReturn().getRequest().getSession();
    }

    private Map<String, Object> publishedActivity(String title, int capacity) {
        OffsetDateTime now = OffsetDateTime.now(SHANGHAI);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("titleFont", "serif");
        body.put("title", title);
        body.put("coverUrl", "/images/campus-music-portrait.webp");
        body.put("categoryId", 104);
        body.put("campus", "普陀校区");
        body.put("location", "大学生活动中心");
        body.put("organizerName", "测试组织方");
        body.put("summary", "这是一条可公开展示的活动简介。");
        body.put("description", "这是一条可公开展示的活动简介。");
        body.put("registrationStart", now.minusHours(1).toString());
        body.put("registrationEnd", now.plusDays(2).toString());
        body.put("startTime", now.plusDays(3).toString());
        body.put("endTime", now.plusDays(3).plusHours(2).toString());
        body.put("capacity", capacity);
        body.put("publishStatus", "published");
        return body;
    }
}
