package cn.actiful;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/activities")
public class MyActivityController {
    private final ActivityService activities;

    public MyActivityController(ActivityService activities) {
        this.activities = activities;
    }

    @GetMapping
    Map<String, Object> list(HttpServletRequest request) {
        return ProfileController.ok(activities.myActivities(request));
    }

    @GetMapping("/{id}")
    Map<String, Object> get(@PathVariable long id, HttpServletRequest request) {
        return ProfileController.ok(activities.owned(id, request));
    }

    @PostMapping
    Map<String, Object> create(
        @RequestBody ActivityService.SaveActivity body,
        HttpServletRequest request
    ) {
        return ProfileController.ok(activities.create(body, request));
    }

    @PutMapping("/{id}")
    Map<String, Object> update(
        @PathVariable long id,
        @RequestBody ActivityService.SaveActivity body,
        HttpServletRequest request
    ) {
        return ProfileController.ok(activities.update(id, body, request));
    }
}
