package ba.edu.ecommerce_pracenje.notification.dto;

import java.util.List;

public record AdminNotificationListResponse(
        List<AdminNotificationResponse> notifications,
        long unreadCount) {
}
