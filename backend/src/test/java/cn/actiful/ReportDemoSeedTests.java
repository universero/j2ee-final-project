package cn.actiful;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Timestamp;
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
