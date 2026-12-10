package ba.edu.ecommerce_pracenje.notification.dto;

import ba.edu.ecommerce_pracenje.notification.entity.AdminNotification;
import java.time.LocalDateTime;

public record AdminNotificationResponse(
        Long id,
        String title,
        String message,
        String type,
        Long orderId,
        boolean read,
        LocalDateTime createdAt) {

    public static AdminNotificationResponse from(AdminNotification notification) {
        return new AdminNotificationResponse(
                notification.getId(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getType(),
                notification.getOrderId(),
                notification.isRead(),
                notification.getCreatedAt());
    }
}
