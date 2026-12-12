package cn.actiful;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:activity-seed-test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
    "spring.datasource.driver-class-name=org.h2.Driver"
})
@ActiveProfiles("dev")
class ActivitySeedDataTests {
    private static final Map<String, List<Integer>> FILTER_CATEGORIES = Map.of(
        "LECTURE", List.of(101),
        "COMPETITION", List.of(201, 203),
        "SPORTS", List.of(202),
        "CLUB", List.of(102, 103),
        "VOLUNTEER", List.of(301, 302),
        "ART", List.of(104, 203),
        "OTHER", List.of(401, 402)
    );

    @Autowired
    JdbcTemplate db;

    @Autowired
    ActivityService activities;

    @Test
    void seedDataKeepsEveryFrontendFilterUsefulOnBothCampuses() {
        Integer published = db.queryForObject(
            "SELECT COUNT(*) FROM activities WHERE publish_status='published'",
            Integer.class
        );
        assertThat(published).isGreaterThanOrEqualTo(22);

        for (String campus : List.of("普陀校区", "闵行校区")) {
            for (Map.Entry<String, List<Integer>> filter : FILTER_CATEGORIES.entrySet()) {
                String placeholders = String.join(",", filter.getValue().stream().map(id -> "?").toList());
                Object[] args = new Object[filter.getValue().size() + 1];
                args[0] = campus;
                for (int i = 0; i < filter.getValue().size(); i++) {
                    args[i + 1] = filter.getValue().get(i);
                }

                Integer matches = db.queryForObject("""
                    SELECT COUNT(*) FROM activities
                    WHERE publish_status='published'
                      AND campus=?
                      AND category_id IN (%s)
                      AND registration_start<=CURRENT_TIMESTAMP
                      AND registration_end>CURRENT_TIMESTAMP
                      AND start_time>CURRENT_TIMESTAMP
                    """.formatted(placeholders), Integer.class, args);

                assertThat(matches)
                    .as("%s should have an open %s activity", campus, filter.getKey())
                    .isPositive();

                Map<String, Object> page = activities.listPublic(
                    null, campus, filter.getKey(), null, null, "START_TIME_ASC", 1, 50
                );
                assertThat(((Number) page.get("total")).longValue())
                    .as("the public API should expose %s / %s", campus, filter.getKey())
                    .isPositive();
            }
        }
    }
}
