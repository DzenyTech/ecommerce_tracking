package ba.edu.ecommerce_pracenje.notification.repository;

import ba.edu.ecommerce_pracenje.notification.entity.AdminNotification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdminNotificationRepository extends JpaRepository<AdminNotification, Long> {
    List<AdminNotification> findAllByOrderByCreatedAtDesc();
    long countByReadFalse();
}
