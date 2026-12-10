package ba.edu.ecommerce_pracenje.webhook.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "webhook_events")
public class WebhookEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "easypost_event_id", nullable = false, unique = true, length = 100)
    private String easyPostEventId;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Column(nullable = false, columnDefinition = "json")
    private String payload;

    @Column(name = "processing_status", nullable = false, length = 30)
    private String processingStatus = "PENDING";

    @Column(name = "received_at", insertable = false, updatable = false)
    private LocalDateTime receivedAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    protected WebhookEvent() {
    }

    public WebhookEvent(String easyPostEventId, String eventType, String payload) {
        this.easyPostEventId = easyPostEventId;
        this.eventType = eventType;
        this.payload = payload;
    }

    public String getProcessingStatus() { return processingStatus; }
    public void setProcessingStatus(String processingStatus) { this.processingStatus = processingStatus; }
    public void setProcessedAt(LocalDateTime processedAt) { this.processedAt = processedAt; }
}
