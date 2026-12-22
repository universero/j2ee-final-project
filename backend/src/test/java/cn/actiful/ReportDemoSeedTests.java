package cn.actiful;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

class ReportDemoSeedTests {
    @Test
    void loadsAllReportActivitiesAndCanBeRunTwice() {
        var dataSource = new DriverManagerDataSource(
            "jdbc:h2:mem:report-seeds;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
            "sa",
            ""
        );
        var populator = new ResourceDatabasePopulator(
            new ClassPathResource("dev-schema.sql"),
            new ClassPathResource("dev-report-activities.sql")
        );

        populator.execute(dataSource);
        populator.execute(dataSource);

        var db = new JdbcTemplate(dataSource);
        assertEquals(60, count(db,
            "SELECT COUNT(*) FROM activities WHERE id BETWEEN 1101 AND 1160"));
        assertEquals(60, count(db,
            "SELECT COUNT(DISTINCT title) FROM activities WHERE id BETWEEN 1101 AND 1160"));
        assertEquals(11, count(db,
            "SELECT COUNT(DISTINCT category_id) FROM activities WHERE id BETWEEN 1101 AND 1160"));
        assertEquals(20, campusCount(db, "普陀校区"));
        assertEquals(20, campusCount(db, "闵行校区"));
        assertEquals(20, campusCount(db, "临港校区"));

        var reportPreparationTime = Timestamp.valueOf("2026-12-10 12:00:00");
        assertEquals(60, db.queryForObject("""
            SELECT COUNT(*) FROM activities
            WHERE id BETWEEN 1101 AND 1160
              AND publish_status = 'published'
              AND registration_start <= ?
              AND registration_end > ?
              AND start_time > ?
            """, Integer.class,
            reportPreparationTime, reportPreparationTime, reportPreparationTime));
    }

    @Test
    void refreshesOnlyScheduleAndCuratedCovers() throws Exception {
        var dataSource = new DriverManagerDataSource(
            "jdbc:h2:mem:report-refresh;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
            "sa",
            ""
        );
        new ResourceDatabasePopulator(
            new ClassPathResource("dev-schema.sql"),
            new ClassPathResource("dev-report-activities.sql")
        ).execute(dataSource);

        var db = new JdbcTemplate(dataSource);
        db.update("UPDATE activities SET cover_url='/images/campus-music.webp' " +
            "WHERE id BETWEEN 1101 AND 1160");
        db.update("""
            UPDATE activities
            SET title='手工保留的活动名称', summary='手工保留的活动内容',
                cover_url='/images/campus-music.webp'
            WHERE id=1101
            """);

        var now = LocalDateTime.of(2030, 1, 10, 12, 0);
        DevReportSchedule.refresh(dataSource, now);
        DevReportSchedule.refresh(dataSource, now.plusDays(1));

        assertEquals("手工保留的活动名称",
            db.queryForObject("SELECT title FROM activities WHERE id=1101", String.class));
        assertEquals("手工保留的活动内容",
            db.queryForObject("SELECT summary FROM activities WHERE id=1101", String.class));
        assertTrue(db.queryForObject(
            "SELECT cover_url FROM activities WHERE id=1101", String.class).endsWith(".jpg"));
        assertEquals(28, count(db,
            "SELECT COUNT(DISTINCT cover_url) FROM activities WHERE id BETWEEN 1101 AND 1160"));
        assertEquals("/images/campus-badminton-doubles.jpg",
            db.queryForObject("SELECT cover_url FROM activities WHERE id=1122", String.class));
        assertEquals("/images/campus-basketball-game.jpg",
            db.queryForObject("SELECT cover_url FROM activities WHERE id=1123", String.class));
        assertEquals("/images/campus-table-tennis.jpg",
            db.queryForObject("SELECT cover_url FROM activities WHERE id=1126", String.class));
        assertEquals(60, db.queryForObject("""
            SELECT COUNT(*) FROM activities
            WHERE id BETWEEN 1101 AND 1160
              AND registration_start <= ?
              AND registration_end > ?
              AND start_time > ?
            """, Integer.class,
            Timestamp.valueOf(now.plusDays(1)),
            Timestamp.valueOf(now.plusDays(1)),
            Timestamp.valueOf(now.plusDays(1))));
    }

    @Test
    void matchesShowcaseTitlesIncludingDatedExtraSessions() {
        assertEquals("/images/campus-badminton-doubles.jpg",
            ActivityCovers.choose(202, "羽毛球混双擂台赛 · 2030-01-11 加场", "普陀校区"));
        assertEquals("/images/campus-basketball-game.jpg",
            ActivityCovers.choose(202, "篮球技巧接力赛", "闵行校区"));
        assertEquals("/images/campus-table-tennis.jpg",
            ActivityCovers.choose(202, "乒乓球新生挑战赛", "临港校区"));
        assertEquals("/images/campus-game-art-portfolio.jpg",
            ActivityCovers.choose(102, "游戏美术师的色彩手册", "普陀校区"));
        assertEquals("/images/campus-renewable-energy-talk.jpg",
            ActivityCovers.choose(102, "从实验室到新能源车间", "闵行校区"));
        assertEquals("/images/campus-animation-storyboard.jpg",
            ActivityCovers.choose(103, "动画短片《风筝》分镜手记", "临港校区"));
        assertEquals("/images/campus-radio-drama-studio.jpg",
            ActivityCovers.choose(103, "播客《课间十分钟》听友会", "普陀校区"));
        assertEquals("/images/campus-cyanotype-workshop.jpg",
            ActivityCovers.choose(104, "把树叶印在纸上·蓝晒体验", "闵行校区"));
        assertEquals("/images/campus-algorithm-contest.jpg",
            ActivityCovers.choose(201, "共享单车调度建模赛", "临港校区"));
        assertEquals("/images/campus-library-volunteer.jpg",
            ActivityCovers.choose(301, "旧书整理与共享书架维护", "普陀校区"));
    }

    private int campusCount(JdbcTemplate db, String campus) {
        return db.queryForObject(
            "SELECT COUNT(*) FROM activities WHERE id BETWEEN 1101 AND 1160 AND campus = ?",
            Integer.class,
            campus
        );
    }

    private int count(JdbcTemplate db, String sql) {
        return db.queryForObject(sql, Integer.class);
    }
}
