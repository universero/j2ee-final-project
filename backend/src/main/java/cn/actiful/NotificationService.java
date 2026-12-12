package cn.actiful;

import jakarta.servlet.http.HttpServletRequest;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * 活动通知：报名确认与日程提醒。
 *
 * <p>通知写入 notifications 表，(user_id, activity_id, dedup_key) 唯一索引保证同一事件只推送
 * 一次。定时任务每分钟扫描已报名且即将开始的活动，服务重启后再次扫描也不会重复推送。
 */
@Service
public class NotificationService {
    static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm");
    static final String REGISTRATION = "REGISTRATION";
    static final String REMINDER_DAY = "REMINDER_DAY";
    static final String REMINDER_HOUR = "REMINDER_HOUR";

    private final JdbcTemplate db;
    private final ProfileController profiles;

    public NotificationService(JdbcTemplate db, ProfileController profiles) {
        this.db = db;
        this.profiles = profiles;
    }

    public Map<String, Object> list(HttpServletRequest request) {
        long userId = profiles.user(request);
        List<Map<String, Object>> items = db.query(
            """
            SELECT id,activity_id,type,title,content,read_at,created_at
              FROM notifications WHERE user_id=? ORDER BY id DESC LIMIT 30
            """,
            (rs, rowNum) -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", rs.getLong("id"));
                item.put("activityId", rs.getLong("activity_id"));
                item.put("type", rs.getString("type"));
                item.put("title", rs.getString("title"));
                item.put("content", rs.getString("content"));
                item.put("read", rs.getTimestamp("read_at") != null);
                item.put("createdAt", format(rs.getTimestamp("created_at")));
                return item;
            }, userId);
        Integer unread =
            db.queryForObject("SELECT COUNT(*) FROM notifications WHERE user_id=? AND read_at IS NULL",
                Integer.class, userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", items);
        result.put("unread", unread == null ? 0 : unread);
        return result;
    }

    public Map<String, Object> markRead(HttpServletRequest request, long id) {
        long userId = profiles.user(request);
        db.update("""
            UPDATE notifications SET read_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP
             WHERE id=? AND user_id=? AND read_at IS NULL
            """, id, userId);
        return unread(userId);
    }

    public Map<String, Object> markAllRead(HttpServletRequest request) {
        long userId = profiles.user(request);
        db.update("""
            UPDATE notifications SET read_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP
             WHERE user_id=? AND read_at IS NULL
            """, userId);
        return unread(userId);
    }

    private Map<String, Object> unread(long userId) {
        Integer count = db.queryForObject(
            "SELECT COUNT(*) FROM notifications WHERE user_id=? AND read_at IS NULL",
            Integer.class, userId);
        return Map.of("unread", count == null ? 0 : count);
    }

    /** 报名成功后立即确认。同一分钟内重复报名共用一个去重键，不会重复推送。 */
    public void notifyRegistration(
        long userId, long activityId, String title, LocalDateTime startTime, LocalDateTime registeredAt) {
        String dedupKey = REGISTRATION + ":" + TIME.format(registeredAt);
        if (startTime == null) {
            insert(userId, activityId, REGISTRATION, dedupKey, title, "报名成功！《" + title + "》已收到你的报名。");
            return;
        }
        insert(userId, activityId, REGISTRATION, dedupKey, title,
            "报名成功！《" + title + "》将于 " + TIME.format(startTime) + " 开始，留意日程安排。");
    }

    /**
     * 扫描已报名、即将开始的活动并推送提醒。窗口错开：开始前 24 小时内（且大于 1 小时）推送
     * REMINDER_DAY，最后 1 小时内推送 REMINDER_HOUR。服务停机后再次启动仍会补发窗口内的提醒，
     * 唯一索引保证不重复。
     */
    @Scheduled(
        fixedDelayString = "${actiful.notification-sweep-interval-ms:60000}",
        initialDelayString = "${actiful.notification-sweep-initial-delay-ms:15000}")
    public void sendScheduledReminders() {
        LocalDateTime now = LocalDateTime.now(SHANGHAI);
        remindBetween(now.plusHours(1), now.plusHours(24), REMINDER_DAY, "记得安排时间参加。");
        remindBetween(now, now.plusHours(1), REMINDER_HOUR, "快到时间了，准时前往参加吧！");
    }

    private void remindBetween(LocalDateTime from, LocalDateTime to, String type, String tail) {
        List<Map<String, Object>> rows = db.query(
            """
            SELECT r.user_id, a.id AS activity_id, a.title, a.start_time
              FROM activity_registrations r
              JOIN activities a ON a.id = r.activity_id
             WHERE r.registration_status='CONFIRMED'
               AND a.publish_status='published'
               AND a.start_time > ? AND a.start_time <= ?
             ORDER BY a.start_time, a.id
            """,
            (rs, rowNum) -> Map.<String, Object>of(
                "userId", rs.getLong("user_id"),
                "activityId", rs.getLong("activity_id"),
                "title", Objects.toString(rs.getString("title"), ""),
                "startTime", rs.getTimestamp("start_time")),
            from, to);
        for (Map<String, Object> row : rows) {
            String title = Objects.toString(row.get("title"), "").trim();
            if (title.isEmpty()) title = "未命名活动";
            String time = TIME.format(((Timestamp) row.get("startTime")).toLocalDateTime());
            insert(
                (Long) row.get("userId"), (Long) row.get("activityId"), type, type, title,
                "你报名的《" + title + "》将于 " + time + " 开始，" + tail);
        }
    }

    private void insert(
        long userId, long activityId, String type, String dedupKey, String title, String content) {
        try {
            db.update(
                """
                INSERT INTO notifications(user_id,activity_id,type,dedup_key,title,content)
                VALUES(?,?,?,?,?,?)
                """,
                userId, activityId, type, dedupKey, title, content);
        } catch (DataIntegrityViolationException ignored) {
            // 同一事件已经推送过（唯一索引兜底），跳过即可。
        }
    }

    private static String format(Timestamp value) {
        return value == null ? "" : value.toLocalDateTime().atZone(SHANGHAI).toOffsetDateTime().toString();
    }
}
