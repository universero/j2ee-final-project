package cn.actiful;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import javax.sql.DataSource;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

/**
 * Keeps the small dev/report fixture current without replacing activity content.
 * Missing data is inserted once; later starts refresh only the schedule and covers.
 */
@Configuration
@Profile("dev & !showcase")
class DevReportSchedule implements ApplicationRunner {
    private static final int FIRST_ID = 1101;
    private static final int LAST_ID = 1160;
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final DataSource source;

    DevReportSchedule(DataSource source) {
        this.source = source;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        ensureSeeded();
        refresh(source, LocalDateTime.now(ZONE).withNano(0));
    }

    private void ensureSeeded() throws Exception {
        int count;
        try (var db = source.getConnection();
             var statement = db.prepareStatement(
                 "SELECT COUNT(*) FROM activities WHERE id BETWEEN ? AND ?")) {
            statement.setInt(1, FIRST_ID);
            statement.setInt(2, LAST_ID);
            try (var result = statement.executeQuery()) {
                result.next();
                count = result.getInt(1);
            }
        }
        if (count == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("dev-report-activities.sql"))
                .execute(source);
        } else if (count != LAST_ID - FIRST_ID + 1) {
            System.err.println("开发演示活动只有 " + count + " 条；为保护手工修改，本次不重建活动内容。");
        }
    }

    static void refresh(DataSource source, LocalDateTime now) throws Exception {
        try (var db = source.getConnection()) {
            db.setAutoCommit(false);
            try (var query = db.prepareStatement("""
                    SELECT id, title, category_id, campus, cover_url, registration_start
                    FROM activities
                    WHERE id BETWEEN ? AND ?
                    ORDER BY id
                    """);
                 var updateTimes = db.prepareStatement("""
                    UPDATE activities
                    SET registration_start=?, registration_end=?, start_time=?, end_time=?
                    WHERE id=?
                    """);
                 var updateCover = db.prepareStatement(
                    "UPDATE activities SET cover_url=? WHERE id=?")) {
                query.setInt(1, FIRST_ID);
                query.setInt(2, LAST_ID);
                int index = 0;
                try (var rows = query.executeQuery()) {
                    while (rows.next()) {
                        long id = rows.getLong("id");
                        int category = rows.getInt("category_id");
                        String title = rows.getString("title");
                        String campus = rows.getString("campus");

                        int hour = new int[]{9, 14, 18}[index % 3];
                        var start = now.toLocalDate().plusDays(1L + index / 3L).atTime(hour, 0);
                        long minutes = switch (category) {
                            case 201, 202, 203, 302, 401, 402 -> 120;
                            default -> 90;
                        };
                        var end = start.plus(Duration.ofMinutes(minutes));
                        var registrationStart = rows.getTimestamp("registration_start");
                        var openFrom = now.minusDays(2);
                        if (registrationStart != null && registrationStart.toLocalDateTime().isBefore(openFrom)) {
                            openFrom = registrationStart.toLocalDateTime();
                        }

                        updateTimes.setTimestamp(1, Timestamp.valueOf(openFrom));
                        updateTimes.setTimestamp(2, Timestamp.valueOf(start.minusMinutes(30)));
                        updateTimes.setTimestamp(3, Timestamp.valueOf(start));
                        updateTimes.setTimestamp(4, Timestamp.valueOf(end));
                        updateTimes.setLong(5, id);
                        updateTimes.addBatch();

                        String expectedCover = ActivityCovers.choose(category, title, campus);
                        if (!expectedCover.equals(rows.getString("cover_url"))) {
                            updateCover.setString(1, expectedCover);
                            updateCover.setLong(2, id);
                            updateCover.addBatch();
                        }
                        index++;
                    }
                }
                updateTimes.executeBatch();
                updateCover.executeBatch();
                db.commit();
                System.out.println("开发演示排期已刷新：保留活动名称和内容，仅更新可报名时间与活动封面。");
            } catch (Exception error) {
                db.rollback();
                throw error;
            } finally {
                db.setAutoCommit(true);
            }
        }
    }
}
