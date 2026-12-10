package ba.edu.ecommerce_pracenje.webhook.service;

import ba.edu.ecommerce_pracenje.shipment.service.ShipmentService;
import ba.edu.ecommerce_pracenje.webhook.entity.WebhookEvent;
import ba.edu.ecommerce_pracenje.webhook.repository.WebhookEventRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;

@Service
public class EasyPostWebhookService {
    private final EasyPostWebhookSignatureVerifier signatureVerifier;
    private final WebhookEventRepository webhookEvents;
    private final ShipmentService shipments;
    private final ObjectMapper objectMapper;

    public EasyPostWebhookService(
            EasyPostWebhookSignatureVerifier signatureVerifier,
            WebhookEventRepository webhookEvents,
            ShipmentService shipments,
            ObjectMapper objectMapper) {
        this.signatureVerifier = signatureVerifier;
        this.webhookEvents = webhookEvents;
        this.shipments = shipments;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void receive(String rawPayload, String signature) {
        if (!signatureVerifier.isValid(rawPayload, signature)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid EasyPost webhook signature.");
        }

        JsonNode event;
        try {
            event = objectMapper.readTree(rawPayload);
        } catch (JacksonException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid webhook JSON.", exception);
        }

        String eventId = text(event, "id");
        if (eventId == null || eventId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "EasyPost webhook is missing its event ID.");
        }
        if (webhookEvents.existsByEasyPostEventId(eventId)) {
            return;
        }

        String eventType = firstNonBlank(text(event, "type"), text(event, "description"), "unknown");
        WebhookEvent savedEvent = webhookEvents.saveAndFlush(
                new WebhookEvent(eventId, eventType, rawPayload));
        JsonNode result = event.path("result");
        String objectType = text(result, "object");
        if ("tracker.updated".equalsIgnoreCase(eventType)
                || "Tracker".equalsIgnoreCase(objectType)) {
            shipments.processTrackerEvent(result);
            savedEvent.setProcessingStatus("PROCESSED");
        } else {
            savedEvent.setProcessingStatus("IGNORED");
        }
        savedEvent.setProcessedAt(LocalDateTime.now());
        webhookEvents.save(savedEvent);
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }

    private String firstNonBlank(String first, String second, String fallback) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        if (second != null && !second.isBlank()) {
            return second;
        }
        return fallback;
    }
}
