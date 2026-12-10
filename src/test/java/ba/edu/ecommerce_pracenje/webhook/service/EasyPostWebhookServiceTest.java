package ba.edu.ecommerce_pracenje.webhook.service;

import ba.edu.ecommerce_pracenje.shipment.service.ShipmentService;
import ba.edu.ecommerce_pracenje.webhook.entity.WebhookEvent;
import ba.edu.ecommerce_pracenje.webhook.repository.WebhookEventRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EasyPostWebhookServiceTest {
    private static final String SECRET = "webhook-secret";
    private static final String PAYLOAD = """
            {"id":"evt_test","type":"tracker.updated","result":{"object":"Tracker","id":"trk_test"}}
            """;

    @Test
    void processesTrackerWebhookAndStoresIt() throws Exception {
        WebhookEventRepository repository = mock(WebhookEventRepository.class);
        ShipmentService shipmentService = mock(ShipmentService.class);
        when(repository.existsByEasyPostEventId("evt_test")).thenReturn(false);
        when(repository.saveAndFlush(any(WebhookEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        EasyPostWebhookService service = service(repository, shipmentService);

        service.receive(PAYLOAD, signature(PAYLOAD));

        verify(shipmentService).processTrackerEvent(any(JsonNode.class));
        verify(repository).save(any(WebhookEvent.class));
    }

    @Test
    void ignoresPreviouslyProcessedWebhookDelivery() throws Exception {
        WebhookEventRepository repository = mock(WebhookEventRepository.class);
        ShipmentService shipmentService = mock(ShipmentService.class);
        when(repository.existsByEasyPostEventId("evt_test")).thenReturn(true);
        EasyPostWebhookService service = service(repository, shipmentService);

        service.receive(PAYLOAD, signature(PAYLOAD));

        verifyNoInteractions(shipmentService);
        verify(repository, never()).saveAndFlush(any());
    }

    private EasyPostWebhookService service(
            WebhookEventRepository repository,
            ShipmentService shipmentService) {
        return new EasyPostWebhookService(
                new EasyPostWebhookSignatureVerifier(SECRET),
                repository,
                shipmentService,
                new ObjectMapper());
    }

    private String signature(String payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "hmac-sha256-hex=" + HexFormat.of().formatHex(
                mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }
}
