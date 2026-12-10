package ba.edu.ecommerce_pracenje.notification.service;

import ba.edu.ecommerce_pracenje.common.exception.ResourceNotFoundException;
import ba.edu.ecommerce_pracenje.notification.dto.AdminNotificationListResponse;
import ba.edu.ecommerce_pracenje.notification.dto.AdminNotificationResponse;
import ba.edu.ecommerce_pracenje.notification.entity.AdminNotification;
import ba.edu.ecommerce_pracenje.notification.repository.AdminNotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminNotificationService {
    private final AdminNotificationRepository notifications;

    public AdminNotificationService(AdminNotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional
    public void create(String title, String message, String type, Long orderId) {
        notifications.save(new AdminNotification(title, message, type, orderId));
    }

    @Transactional(readOnly = true)
    public AdminNotificationListResponse all() {
        return new AdminNotificationListResponse(
                notifications.findAllByOrderByCreatedAtDesc().stream()
                        .map(AdminNotificationResponse::from)
                        .toList(),
                notifications.countByReadFalse());
    }

    @Transactional
    public AdminNotificationResponse markRead(Long id) {
        AdminNotification notification = notifications.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + id));
        notification.setRead(true);
        return AdminNotificationResponse.from(notifications.save(notification));
    }
}
