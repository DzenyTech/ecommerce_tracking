package ba.edu.ecommerce_pracenje.notification.controller;

import ba.edu.ecommerce_pracenje.auth.entity.UserRole;
import ba.edu.ecommerce_pracenje.auth.service.AuthService;
import ba.edu.ecommerce_pracenje.notification.dto.AdminNotificationListResponse;
import ba.edu.ecommerce_pracenje.notification.dto.AdminNotificationResponse;
import ba.edu.ecommerce_pracenje.notification.service.AdminNotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
public class AdminNotificationController {
    private final AdminNotificationService notifications;
    private final AuthService auth;

    public AdminNotificationController(AdminNotificationService notifications, AuthService auth) {
        this.notifications = notifications;
        this.auth = auth;
    }

    @GetMapping
    public AdminNotificationListResponse all(HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        return notifications.all();
    }

    @PostMapping("/{id}/read")
    public AdminNotificationResponse markRead(@PathVariable Long id, HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        return notifications.markRead(id);
    }
}
