package cn.actiful;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/notifications")
public class NotificationController {
    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    Map<String, Object> list(HttpServletRequest request) {
        return ProfileController.ok(notifications.list(request));
    }

    @PostMapping("/{id}/read")
    Map<String, Object> read(@PathVariable long id, HttpServletRequest request) {
        return ProfileController.ok(notifications.markRead(request, id));
    }

    @PostMapping("/read-all")
    Map<String, Object> readAll(HttpServletRequest request) {
        return ProfileController.ok(notifications.markAllRead(request));
    }
}
