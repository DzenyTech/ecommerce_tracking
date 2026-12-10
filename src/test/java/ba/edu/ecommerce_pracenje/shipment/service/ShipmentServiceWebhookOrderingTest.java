package ba.edu.ecommerce_pracenje.shipment.service;

import ba.edu.ecommerce_pracenje.returns.repository.ReturnRequestRepository;
import ba.edu.ecommerce_pracenje.shipment.entity.Shipment;
import ba.edu.ecommerce_pracenje.shipment.entity.TrackingEvent;
import ba.edu.ecommerce_pracenje.shipment.repository.ShipmentRepository;
import ba.edu.ecommerce_pracenje.shipment.repository.TrackingEventRepository;
import ba.edu.ecommerce_pracenje.order.repository.CustomerOrderRepository;
import ba.edu.ecommerce_pracenje.customer.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ShipmentServiceWebhookOrderingTest {
    @Test
    void olderWebhookDoesNotRegressDeliveredShipment() throws Exception {
        Shipment shipment = new Shipment();
        shipment.setTrackerId("trk_test");
        shipment.setStatus("delivered");
        TrackingEvent latestSavedEvent = new TrackingEvent(
                shipment,
                "trk_test:latest",
                "delivered",
                null,
                null,
                LocalDateTime.parse("2026-01-02T12:00:00"));

        ShipmentRepository shipments = mock(ShipmentRepository.class);
        TrackingEventRepository events = mock(TrackingEventRepository.class);
        when(shipments.findByTrackerId("trk_test")).thenReturn(Optional.of(shipment));
        when(events.findTopByShipment_IdOrderByEventDateDesc(null))
                .thenReturn(Optional.of(latestSavedEvent));
        when(events.existsByEasyPostEventId(anyString())).thenReturn(true);

        ShipmentService service = new ShipmentService(
                shipments,
                events,
                mock(CustomerOrderRepository.class),
                mock(CustomerRepository.class),
                mock(EasyPostClient.class),
                mock(ReturnRequestRepository.class));
        var oldEvent = new ObjectMapper().readTree("""
                {
                  "id": "trk_test",
                  "status": "in_transit",
                  "tracking_details": [{
                    "datetime": "2026-01-01T12:00:00Z",
                    "status": "in_transit"
                  }]
                }
                """);

        service.processTrackerEvent(oldEvent);

        assertEquals("delivered", shipment.getStatus());
        verify(shipments).save(shipment);
    }
}
