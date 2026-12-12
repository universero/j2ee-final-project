package cn.actiful;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/activities")
public class ActivityController {
    private final ActivityService activities;

    public ActivityController(ActivityService activities) {
        this.activities = activities;
    }

    @GetMapping
    Map<String, Object> list(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String campus,
        @RequestParam(required = false) String category,
        @RequestParam(required = false) String startDate,
        @RequestParam(required = false) String endDate,
        @RequestParam(required = false, defaultValue = "START_TIME_ASC") String sort,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "12") int pageSize
    ) {
        return ProfileController.ok(activities.listPublic(
            keyword, campus, category, startDate, endDate, sort, page, pageSize));
    }

    @GetMapping("/hot")
    Map<String, Object> hot(
        @RequestParam(required = false) String campus,
        @RequestParam(defaultValue = "6") int limit
    ) {
        return ProfileController.ok(activities.hot(campus, limit));
    }

    @GetMapping("/{id}")
    Map<String, Object> detail(@PathVariable long id, HttpServletRequest request) {
        return ProfileController.ok(activities.detail(id, request));
    }

    @PostMapping("/{id}/registrations")
    Map<String, Object> register(@PathVariable long id, HttpServletRequest request) {
        return ProfileController.ok(activities.register(id, request));
    }

    @DeleteMapping("/{id}/registrations/me")
    Map<String, Object> cancel(@PathVariable long id, HttpServletRequest request) {
        return ProfileController.ok(activities.cancel(id, request));
    }
}
