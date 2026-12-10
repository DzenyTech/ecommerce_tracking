package ba.edu.ecommerce_pracenje.webhook.repository;

import ba.edu.ecommerce_pracenje.webhook.entity.WebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookEventRepository extends JpaRepository<WebhookEvent, Long> {
    boolean existsByEasyPostEventId(String easyPostEventId);
}
