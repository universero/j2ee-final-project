package cn.actiful;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.net.URISyntaxException;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityService {
    @org.springframework.beans.factory.annotation.Value("${actiful.demo-empty-cover:false}")
    private boolean allowEmptyCover;
    @org.springframework.beans.factory.annotation.Value("${actiful.showcase:false}")
    private boolean showcase;
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final String ACTIVITY_SELECT = """
        SELECT a.id,a.title_font,a.title,a.cover_url,a.category_id,c.name AS category_name,
               a.campus,a.department,a.location,a.organizer_name,a.summary,a.description,
               a.registration_start,a.registration_end,a.start_time,a.end_time,a.capacity,
               a.publish_status,a.created_by,a.created_at,a.updated_at
          FROM activities a
          LEFT JOIN activity_categories c ON c.id=a.category_id
        """;
    private static final Map<String, List<Long>> LEGACY_CATEGORY_IDS = Map.of(
        "LECTURE", List.of(101L),
        "COMPETITION", List.of(201L, 203L),
        "SPORTS", List.of(202L),
        "CLUB", List.of(102L, 103L),
        "VOLUNTEER", List.of(301L, 302L),
        "ART", List.of(104L, 203L),
        "OTHER", List.of(401L, 402L)
    );

    private final JdbcTemplate db;
    private final ProfileController profiles;
    private final NotificationService notifications;

    public ActivityService(JdbcTemplate db, ProfileController profiles, NotificationService notifications) {
        this.db = db;
        this.profiles = profiles;
        this.notifications = notifications;
    }

    public record SaveActivity(
        String titleFont,
        String title,
        String coverUrl,
        Long categoryId,
        String campus,
        String location,
        String organizerName,
        String summary,
        String description,
        String registrationStart,
        String registrationEnd,
        String startTime,
        String endTime,
        Integer capacity,
        String publishStatus
    ) {}

    private record ActivityRow(
        long id,
        String titleFont,
        String title,
        String coverUrl,
        Long categoryId,
        String categoryName,
        String campus,
        String department,
        String location,
        String organizerName,
        String summary,
        String description,
        LocalDateTime registrationStart,
        LocalDateTime registrationEnd,
        LocalDateTime startTime,
        LocalDateTime endTime,
        Integer capacity,
        String publishStatus,
        long createdBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
    ) {}

    private record NormalizedActivity(
        String titleFont,
        String title,
        String coverUrl,
        Long categoryId,
        String campus,
        String location,
        String organizerName,
        String summary,
        LocalDateTime registrationStart,
        LocalDateTime registrationEnd,
        LocalDateTime startTime,
        LocalDateTime endTime,
        Integer capacity,
        String publishStatus
    ) {}

    private final RowMapper<ActivityRow> activityMapper = (rs, rowNum) -> new ActivityRow(
        rs.getLong("id"),
        Objects.toString(rs.getString("title_font"), "sans"),
        Objects.toString(rs.getString("title"), ""),
        Objects.toString(rs.getString("cover_url"), ""),
        rs.getObject("category_id") == null ? null : rs.getLong("category_id"),
        Objects.toString(rs.getString("category_name"), ""),
        Objects.toString(rs.getString("campus"), ""),
        Objects.toString(rs.getString("department"), ""),
        Objects.toString(rs.getString("location"), ""),
        Objects.toString(rs.getString("organizer_name"), ""),
        Objects.toString(rs.getString("summary"), ""),
        Objects.toString(rs.getString("description"), ""),
        local(rs.getTimestamp("registration_start")),
        local(rs.getTimestamp("registration_end")),
        local(rs.getTimestamp("start_time")),
        local(rs.getTimestamp("end_time")),
        rs.getObject("capacity") == null ? null : rs.getInt("capacity"),
        rs.getString("publish_status"),
        rs.getLong("created_by"),
        local(rs.getTimestamp("created_at")),
        local(rs.getTimestamp("updated_at"))
    );

    public Map<String, Object> listPublic(
        String keyword,
        String campus,
        String category,
        String startDate,
        String endDate,
        String sort,
        int page,
        int pageSize
    ) {
        if (page < 1 || pageSize < 1 || pageSize > 50) {
            throw invalid("分页参数超出范围");
        }
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE a.publish_status='published'");
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND LOWER(CONCAT(a.title,' ',a.summary,' ',a.location,' ',a.organizer_name)) LIKE ?");
            args.add("%" + keyword.trim().toLowerCase() + "%");
        }
        if (campus != null && !campus.isBlank()) {
            where.append(" AND a.campus=?");
            args.add(campus.trim());
        }
        if (category != null && !category.isBlank()) {
            List<Long> ids = LEGACY_CATEGORY_IDS.get(category.trim().toUpperCase());
            if (ids == null) throw invalid("未知的活动分类");
            where.append(" AND a.category_id IN (")
                .append(String.join(",", java.util.Collections.nCopies(ids.size(), "?")))
                .append(")");
            args.addAll(ids);
        }
        if (startDate != null && !startDate.isBlank()) {
            where.append(" AND a.start_time>=?");
            args.add(parseDate(startDate, "startDate").atStartOfDay());
        }
        if (endDate != null && !endDate.isBlank()) {
            where.append(" AND a.start_time<?");
            args.add(parseDate(endDate, "endDate").plusDays(1).atStartOfDay());
        }

        String countSql = "SELECT COUNT(*) FROM activities a" + where;
        long total = Objects.requireNonNull(db.queryForObject(countSql, Long.class, args.toArray()));
        String order = switch (Objects.toString(sort, "START_TIME_ASC")) {
            case "HOT_DESC" -> " participant_count DESC,a.start_time ASC,a.id ASC";
            case "CREATED_AT_DESC" -> " a.created_at DESC,a.id DESC";
            case "START_TIME_ASC", "" -> " a.start_time ASC,a.id ASC";
            default -> throw invalid("未知的排序方式");
        };
        String sql = """
            SELECT a.id,a.title_font,a.title,a.cover_url,a.category_id,a.campus,a.location,
                   a.summary,a.start_time,a.publish_status,
                   (SELECT COUNT(*) FROM activity_registrations r
                     WHERE r.activity_id=a.id AND r.registration_status='CONFIRMED') participant_count
              FROM activities a
            """ + where + " ORDER BY" + order + " LIMIT ? OFFSET ?";
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(pageSize);
        pageArgs.add((page - 1) * pageSize);
        List<Map<String, Object>> items = db.query(sql, (rs, rowNum) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            long id = rs.getLong("id");
            long categoryId = rs.getObject("category_id") == null ? 0 : rs.getLong("category_id");
            String cover = Objects.toString(rs.getString("cover_url"), "");
            item.put("id", id);
            item.put("titleFont", Objects.toString(rs.getString("title_font"), "sans"));
            item.put("title", Objects.toString(rs.getString("title"), "未命名活动"));
            item.put("coverImageUrl", cover);
            item.put("coverUrl", cover);
            item.put("category", legacyCategory(categoryId));
            item.put("categoryId", categoryId);
            item.put("campus", Objects.toString(rs.getString("campus"), ""));
            item.put("location", Objects.toString(rs.getString("location"), ""));
            item.put("description", Objects.toString(rs.getString("summary"), ""));
            item.put("summary", Objects.toString(rs.getString("summary"), ""));
            item.put("startTime", format(local(rs.getTimestamp("start_time"))));
            item.put("participantCount", rs.getInt("participant_count"));
            item.put("publishStatus", rs.getString("publish_status"));
            item.put("campus", rs.getString("campus"));
            item.put("location", rs.getString("location"));
            return item;
        }, pageArgs.toArray());
        int totalPages = total == 0 ? 0 : (int) ((total + pageSize - 1) / pageSize);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", items);
        result.put("page", page);
        result.put("pageSize", pageSize);
        result.put("total", total);
        result.put("totalPages", totalPages);
        return result;
    }

    public List<Map<String, Object>> hot(String campus, int limit) {
        if (limit < 1 || limit > 20) throw invalid("limit 必须在 1 到 20 之间");
        List<Object> args = new ArrayList<>();
        String campusFilter = "";
        if (campus != null && !campus.isBlank()) {
            campusFilter = " AND a.campus=?";
            args.add(campus.trim());
        }
        args.add(limit);
        String sql = """
            SELECT a.id,a.title_font,a.title,a.cover_url,
                   (SELECT COUNT(*) FROM activity_registrations r
                     WHERE r.activity_id=a.id AND r.registration_status='CONFIRMED') participant_count
              FROM activities a
             WHERE a.publish_status='published'
            """ + campusFilter + " ORDER BY participant_count DESC,a.start_time ASC,a.id ASC LIMIT ?";
        return db.query(sql, (rs, rowNum) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", rs.getLong("id"));
            item.put("title", rs.getString("title"));
            item.put("titleFont", Objects.toString(rs.getString("title_font"), "sans"));
            item.put("coverImageUrl", Objects.toString(rs.getString("cover_url"), ""));
            return item;
        }, args.toArray());
    }

    public Map<String, Object> detail(long id, HttpServletRequest request) {
        ActivityRow activity = findPublic(id);
        return detail(activity, profiles.optionalUser(request));
    }

    @Transactional
    public Map<String, Object> register(long id, HttpServletRequest request) {
        long userId = profiles.user(request);
        ActivityRow activity = lock(id);
        LocalDateTime now = LocalDateTime.now(SHANGHAI);
        validateWritable(activity, now);
        if (activity.createdBy() == userId) {
            throw conflict("ACTIVITY_CREATOR", "不能报名自己创建的活动");
        }
        Map<String, Object> registration = registration(userId, id);
        if (registration != null && "CONFIRMED".equals(registration.get("status"))) {
            return detail(findPublic(id), userId);
        }
        Map<String, Object> profile = db.queryForMap(
            "SELECT name,email FROM users WHERE id=? AND account_status=1 AND deleted_at IS NULL", userId);
        String name = Objects.toString(profile.get("name"), "").trim();
        String email = Objects.toString(profile.get("email"), "").trim();
        if (name.isEmpty() || email.isEmpty()) {
            throw conflict("PROFILE_INCOMPLETE", "请先补全姓名和邮箱");
        }
        int count = participantCount(id);
        if (activity.capacity() == null || count >= activity.capacity()) {
            throw conflict("CAPACITY_FULL", "活动名额已满");
        }
        if (registration == null) {
            db.update("""
                INSERT INTO activity_registrations
                    (user_id,activity_id,registration_status,applicant_name,applicant_email,registered_at,cancelled_at)
                VALUES(?,?,'CONFIRMED',?,?,?,NULL)
                """, userId, id, name, email, now);
        } else {
            db.update("""
                UPDATE activity_registrations
                   SET registration_status='CONFIRMED',applicant_name=?,applicant_email=?,
                       registered_at=?,cancelled_at=NULL,updated_at=CURRENT_TIMESTAMP
                 WHERE user_id=? AND activity_id=?
                """, name, email, now, userId, id);
        }
        notifications.notifyRegistration(userId, id, activity.title(), activity.startTime(), now);
        return detail(findPublic(id), userId);
    }

    @Transactional
    public Map<String, Object> cancel(long id, HttpServletRequest request) {
        long userId = profiles.user(request);
        ActivityRow activity = lock(id);
        LocalDateTime now = LocalDateTime.now(SHANGHAI);
        validateWritable(activity, now);
        Map<String, Object> registration = registration(userId, id);
        if (registration != null && "CONFIRMED".equals(registration.get("status"))) {
            db.update("""
                UPDATE activity_registrations
                   SET registration_status='CANCELLED',cancelled_at=?,updated_at=CURRENT_TIMESTAMP
                 WHERE user_id=? AND activity_id=?
                """, now, userId, id);
        }
        return detail(findPublic(id), userId);
    }

    public Map<String, Object> myActivities(HttpServletRequest request) {
        long userId = profiles.user(request);
        String columns = "a.id,a.title_font,a.title,a.cover_url,a.start_time,a.publish_status,a.campus,a.location";
        RowMapper<Map<String, Object>> mapper = (rs, rowNum) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(rs.getLong("id")));
            String title = Objects.toString(rs.getString("title"), "").trim();
            item.put("title", title.isEmpty() ? "未命名活动" : title);
            item.put("titleFont", Objects.toString(rs.getString("title_font"), "sans"));
            item.put("coverUrl", Objects.toString(rs.getString("cover_url"), ""));
            item.put("startTime", format(local(rs.getTimestamp("start_time"))));
            item.put("publishStatus", rs.getString("publish_status"));
            item.put("campus", rs.getString("campus"));
            item.put("location", rs.getString("location"));
            return item;
        };
        List<Map<String, Object>> created = db.query(
            "SELECT " + columns + " FROM activities a WHERE a.created_by=? " +
                (showcase ? "" : "AND a.publish_status IN ('draft','published') ") +
                "ORDER BY a.updated_at DESC,a.id DESC",
            mapper, userId);
        List<Map<String, Object>> joined = db.query(
            "SELECT " + columns + " FROM activities a JOIN activity_registrations r ON a.id=r.activity_id " +
                "WHERE r.user_id=? AND r.registration_status='CONFIRMED' AND a.publish_status='published' " +
                "ORDER BY r.registered_at DESC",
            (rs, rowNum) -> {
                Map<String, Object> item = mapper.mapRow(rs, rowNum);
                item.put("joined", true);
                return item;
            }, userId);
        return Map.of("created", created, "joined", joined);
    }

    public Map<String, Object> owned(long id, HttpServletRequest request) {
        long userId = profiles.user(request);
        return owned(findOwned(id, userId));
    }

    @Transactional
    public Map<String, Object> create(SaveActivity input, HttpServletRequest request) {
        long userId = profiles.user(request);
        NormalizedActivity activity = normalize(input);
        String sql = """
            INSERT INTO activities
                (title_font,title,cover_url,category_id,campus,department,location,organizer_name,
                 summary,description,registration_start,registration_end,start_time,end_time,
                 capacity,publish_status,created_by)
            VALUES(?,?,?,?,?,'',?,?,?,?,?,?,?,?,?,?,?)
            """;
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        db.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, new String[]{"id"});
            bind(statement, activity, userId);
            return statement;
        }, keys);
        Number key = keys.getKey();
        if (key == null) throw new IllegalStateException("Database did not return the new activity id");
        return owned(findOwned(key.longValue(), userId));
    }

    @Transactional
    public Map<String, Object> update(long id, SaveActivity input, HttpServletRequest request) {
        long userId = profiles.user(request);
        ActivityRow existing = lock(id);
        if (existing.createdBy() != userId) throw notFound();
        if (!"draft".equals(existing.publishStatus())) {
            throw conflict("ACTIVITY_NOT_DRAFT", "只能编辑尚未发布的草稿");
        }
        NormalizedActivity activity = normalize(input);
        db.update("""
            UPDATE activities
               SET title_font=?,title=?,cover_url=?,category_id=?,campus=?,department='',location=?,
                   organizer_name=?,summary=?,description=?,registration_start=?,registration_end=?,
                   start_time=?,end_time=?,capacity=?,publish_status=?,updated_at=CURRENT_TIMESTAMP
             WHERE id=? AND created_by=? AND publish_status='draft'
            """,
            activity.titleFont(), activity.title(), activity.coverUrl(), activity.categoryId(),
            activity.campus(), activity.location(), activity.organizerName(), activity.summary(),
            activity.summary(), activity.registrationStart(), activity.registrationEnd(),
            activity.startTime(), activity.endTime(), activity.capacity(), activity.publishStatus(),
            id, userId);
        return owned(findOwned(id, userId));
    }

    private void bind(PreparedStatement statement, NormalizedActivity activity, long userId)
        throws java.sql.SQLException {
        int index = 1;
        statement.setString(index++, activity.titleFont());
        statement.setString(index++, activity.title());
        statement.setString(index++, activity.coverUrl());
        statement.setObject(index++, activity.categoryId());
        statement.setString(index++, activity.campus());
        statement.setString(index++, activity.location());
        statement.setString(index++, activity.organizerName());
        statement.setString(index++, activity.summary());
        statement.setString(index++, activity.summary());
        statement.setObject(index++, activity.registrationStart());
        statement.setObject(index++, activity.registrationEnd());
        statement.setObject(index++, activity.startTime());
        statement.setObject(index++, activity.endTime());
        statement.setObject(index++, activity.capacity());
        statement.setString(index++, activity.publishStatus());
        statement.setLong(index, userId);
    }

    private NormalizedActivity normalize(SaveActivity input) {
        if (input == null) throw invalid("请求正文不能为空");
        String titleFont = text(input.titleFont(), 20, "titleFont");
        if (titleFont.isEmpty()) titleFont = "sans";
        if (!List.of("sans", "serif", "kai").contains(titleFont)) {
            throw invalid("titleFont 只能是 sans、serif 或 kai");
        }
        String title = text(input.title(), 200, "title");
        String cover = text(input.coverUrl(), 2048, "coverUrl");
        String campus = text(input.campus(), 100, "campus");
        String location = text(input.location(), 500, "location");
        String organizer = text(input.organizerName(), 200, "organizerName");
        String summary = text(
            input.summary() == null || input.summary().isBlank() ? input.description() : input.summary(),
            10000, "summary");
        String status = text(input.publishStatus(), 20, "publishStatus");
        if (!List.of("draft", "published").contains(status)) {
            throw invalid("publishStatus 只能是 draft 或 published");
        }
        if (!cover.isEmpty()) validateCoverUrl(cover);
        if (input.capacity() != null && (input.capacity() < 1 || input.capacity() > 100000)) {
            throw invalid("capacity 必须在 1 到 100000 之间");
        }
        if (input.categoryId() != null) validateLeafCategory(input.categoryId());

        LocalDateTime registrationStart = parseTime(input.registrationStart(), "registrationStart");
        LocalDateTime registrationEnd = parseTime(input.registrationEnd(), "registrationEnd");
        LocalDateTime startTime = parseTime(input.startTime(), "startTime");
        LocalDateTime endTime = parseTime(input.endTime(), "endTime");
        if ("published".equals(status)) {
            if (title.isEmpty() || (!allowEmptyCover && cover.isEmpty()) || input.categoryId() == null || campus.isEmpty()
                || location.isEmpty() || organizer.isEmpty() || input.capacity() == null
                || registrationStart == null || registrationEnd == null || startTime == null
                || endTime == null) {
                throw invalid("发布活动前请填写完整信息");
            }
            if (!registrationStart.isBefore(registrationEnd)
                || registrationEnd.isAfter(startTime)
                || !startTime.isBefore(endTime)) {
                throw invalid("时间必须满足：报名开始 < 报名截止 <= 活动开始 < 活动结束");
            }
            if (!registrationEnd.isAfter(LocalDateTime.now(SHANGHAI))) {
                throw invalid("报名截止时间必须晚于当前时间");
            }
        }
        return new NormalizedActivity(titleFont, title, cover, input.categoryId(), campus, location,
            organizer, summary, registrationStart, registrationEnd, startTime, endTime,
            input.capacity(), status);
    }

    private void validateCoverUrl(String value) {
        if (value.startsWith("/images/") && !value.contains("..")) return;
        try {
            URI uri = new URI(value);
            if (("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                && uri.getHost() != null) return;
        } catch (URISyntaxException ignored) {
            // Converted to a stable validation error below.
        }
        throw invalid("coverUrl 仅支持 http、https 或 /images/ 下的系统图片");
    }

    private void validateLeafCategory(long categoryId) {
        Integer count = db.queryForObject(
            "SELECT COUNT(*) FROM activity_categories WHERE id=? AND parent_id IS NOT NULL",
            Integer.class, categoryId);
        if (count == null || count != 1) throw invalid("categoryId 必须是有效的叶子分类");
    }

    private Map<String, Object> owned(ActivityRow activity) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(activity.id()));
        result.put("titleFont", activity.titleFont());
        result.put("title", activity.title());
        result.put("coverUrl", activity.coverUrl());
        result.put("categoryId", activity.categoryId());
        result.put("campus", activity.campus());
        result.put("location", activity.location());
        result.put("organizerName", activity.organizerName());
        result.put("summary", activity.summary());
        result.put("description", activity.summary());
        result.put("registrationStart", format(activity.registrationStart()));
        result.put("registrationEnd", format(activity.registrationEnd()));
        result.put("startTime", format(activity.startTime()));
        result.put("endTime", format(activity.endTime()));
        result.put("capacity", activity.capacity());
        result.put("publishStatus", activity.publishStatus());
        result.put("updatedAt", format(activity.updatedAt()));
        return result;
    }

    private Map<String, Object> detail(ActivityRow activity, Long userId) {
        int count = participantCount(activity.id());
        Map<String, Object> registration = userId == null ? null : registration(userId, activity.id());
        boolean joined = registration != null && "CONFIRMED".equals(registration.get("status"));
        LocalDateTime now = LocalDateTime.now(SHANGHAI);
        String registerReason = registerReason(activity, userId, joined, count, now);
        String cancelReason = cancelReason(activity, userId, joined, now);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", activity.id());
        result.put("titleFont", activity.titleFont());
        result.put("title", activity.title());
        result.put("coverUrl", activity.coverUrl());
        result.put("category", activity.categoryName());
        result.put("categoryId", activity.categoryId());
        result.put("campus", activity.campus());
        result.put("department", activity.department());
        result.put("location", activity.location());
        result.put("summary", activity.summary());
        result.put("description", activity.summary().isEmpty() ? activity.description() : activity.summary());
        result.put("organizer", Map.of("name", activity.organizerName()));
        result.put("createdBy", activity.createdBy());
        result.put("registrationStart", format(activity.registrationStart()));
        result.put("registrationEnd", format(activity.registrationEnd()));
        result.put("startTime", format(activity.startTime()));
        result.put("endTime", format(activity.endTime()));
        result.put("publishStatus", activity.publishStatus());
        result.put("participantCount", count);
        result.put("capacity", activity.capacity());
        result.put("createdAt", format(activity.createdAt()));
        result.put("updatedAt", format(activity.updatedAt()));
        result.put("joined", joined);
        result.put("myRegistration", registration);
        result.put("canRegister", registerReason == null);
        result.put("cannotRegisterReason", registerReason);
        result.put("canCancel", cancelReason == null);
        result.put("cannotCancelReason", cancelReason);
        result.put("serverTime", format(now));
        return result;
    }

    private String registerReason(ActivityRow activity, Long userId, boolean joined, int count,
                                  LocalDateTime now) {
        if (userId == null) return "LOGIN_REQUIRED";
        if (activity.createdBy() == userId) return "ACTIVITY_CREATOR";
        if (!"published".equals(activity.publishStatus())) {
            return "cancelled".equals(activity.publishStatus()) ? "ACTIVITY_CANCELLED" : "NOT_PUBLISHED";
        }
        if (joined) return "ALREADY_REGISTERED";
        if (activity.registrationStart() == null || activity.registrationEnd() == null
            || activity.startTime() == null || activity.capacity() == null) return "NOT_PUBLISHED";
        if (now.isBefore(activity.registrationStart())) return "REGISTRATION_NOT_STARTED";
        if (!now.isBefore(activity.registrationEnd())) return "REGISTRATION_CLOSED";
        if (!now.isBefore(activity.startTime())) return "ACTIVITY_STARTED";
        if (count >= activity.capacity()) return "CAPACITY_FULL";
        return null;
    }

    private String cancelReason(ActivityRow activity, Long userId, boolean joined, LocalDateTime now) {
        if (userId == null) return "LOGIN_REQUIRED";
        if (!"published".equals(activity.publishStatus())) {
            return "cancelled".equals(activity.publishStatus()) ? "ACTIVITY_CANCELLED" : "NOT_PUBLISHED";
        }
        if (!joined) return "NOT_REGISTERED";
        if (activity.registrationStart() == null || activity.registrationEnd() == null
            || activity.startTime() == null) return "NOT_PUBLISHED";
        if (now.isBefore(activity.registrationStart())) return "REGISTRATION_NOT_STARTED";
        if (!now.isBefore(activity.registrationEnd())) return "REGISTRATION_CLOSED";
        if (!now.isBefore(activity.startTime())) return "ACTIVITY_STARTED";
        return null;
    }

    private void validateWritable(ActivityRow activity, LocalDateTime now) {
        if ("cancelled".equals(activity.publishStatus())) {
            throw conflict("ACTIVITY_CANCELLED", "活动已取消");
        }
        if (!"published".equals(activity.publishStatus())) {
            throw conflict("NOT_PUBLISHED", "活动当前不可报名");
        }
        if (activity.registrationStart() == null || activity.registrationEnd() == null
            || activity.startTime() == null) {
            throw conflict("NOT_PUBLISHED", "活动报名信息不完整");
        }
        if (now.isBefore(activity.registrationStart())) {
            throw conflict("REGISTRATION_NOT_STARTED", "报名尚未开始");
        }
        if (!now.isBefore(activity.registrationEnd())) {
            throw conflict("REGISTRATION_CLOSED", "报名已经截止");
        }
        if (!now.isBefore(activity.startTime())) {
            throw conflict("ACTIVITY_STARTED", "活动已经开始");
        }
    }

    private ActivityRow findPublic(long id) {
        if (id <= 0) throw invalid("活动 ID 必须为正整数");
        List<ActivityRow> rows = db.query(
            ACTIVITY_SELECT + " WHERE a.id=? AND a.publish_status='published'", activityMapper, id);
        if (rows.isEmpty()) throw notFound();
        return rows.getFirst();
    }

    private ActivityRow findOwned(long id, long userId) {
        if (id <= 0) throw invalid("活动 ID 必须为正整数");
        List<ActivityRow> rows = db.query(
            ACTIVITY_SELECT + " WHERE a.id=? AND a.created_by=?", activityMapper, id, userId);
        if (rows.isEmpty()) throw notFound();
        return rows.getFirst();
    }

    private ActivityRow lock(long id) {
        if (id <= 0) throw invalid("活动 ID 必须为正整数");
        List<ActivityRow> rows = db.query(
            ACTIVITY_SELECT + " WHERE a.id=? FOR UPDATE", activityMapper, id);
        if (rows.isEmpty()) throw notFound();
        return rows.getFirst();
    }

    private Map<String, Object> registration(long userId, long activityId) {
        List<Map<String, Object>> rows = db.query("""
            SELECT id,activity_id,registration_status,registered_at,cancelled_at
              FROM activity_registrations WHERE user_id=? AND activity_id=?
            """, (rs, rowNum) -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", rs.getLong("id"));
                item.put("activityId", rs.getLong("activity_id"));
                item.put("status", rs.getString("registration_status"));
                item.put("registeredAt", format(local(rs.getTimestamp("registered_at"))));
                item.put("cancelledAt", rs.getTimestamp("cancelled_at") == null
                    ? null : format(local(rs.getTimestamp("cancelled_at"))));
                return item;
            }, userId, activityId);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private int participantCount(long activityId) {
        Integer count = db.queryForObject("""
            SELECT COUNT(*) FROM activity_registrations
             WHERE activity_id=? AND registration_status='CONFIRMED'
            """, Integer.class, activityId);
        return count == null ? 0 : count;
    }

    private static LocalDateTime local(Timestamp value) {
        return value == null ? null : value.toLocalDateTime();
    }

    private static String format(LocalDateTime value) {
        return value == null ? "" : value.atZone(SHANGHAI).toOffsetDateTime().toString();
    }

    private static String text(String value, int max, String field) {
        String result = Objects.toString(value, "").trim();
        if (result.length() > max) throw invalid(field + " 长度不能超过 " + max);
        return result;
    }

    private static LocalDateTime parseTime(String value, String field) {
        if (value == null || value.isBlank()) return null;
        try {
            return OffsetDateTime.parse(value.trim()).atZoneSameInstant(SHANGHAI).toLocalDateTime();
        } catch (DateTimeParseException error) {
            throw invalid(field + " 必须是带时区的 ISO 8601 时间");
        }
    }

    private static LocalDate parseDate(String value, String field) {
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException error) {
            throw invalid(field + " 必须使用 YYYY-MM-DD 格式");
        }
    }

    private static String legacyCategory(long categoryId) {
        if (categoryId == 101) return "LECTURE";
        if (categoryId == 201 || categoryId == 203) return "COMPETITION";
        if (categoryId == 202) return "SPORTS";
        if (categoryId == 102 || categoryId == 103) return "CLUB";
        if (categoryId == 301 || categoryId == 302) return "VOLUNTEER";
        if (categoryId == 104) return "ART";
        return "OTHER";
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", message);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "ACTIVITY_NOT_FOUND", "活动不存在或不可访问");
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
