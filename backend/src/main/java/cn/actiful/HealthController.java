package cn.actiful;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {
    private final JdbcTemplate db;

    public HealthController(JdbcTemplate db) {
        this.db = db;
    }

    @GetMapping("/api/health")
    Map<String, Object> health() {
        db.queryForObject("SELECT 1", Integer.class);
        return ProfileController.ok(Map.of(
            "service", "actiful-backend",
            "status", "UP",
            "database", "UP",
            "time", OffsetDateTime.now(ZoneId.of("Asia/Shanghai")).toString()
        ));
    }
}
