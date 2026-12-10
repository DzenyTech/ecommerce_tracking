package ba.edu.ecommerce_pracenje.shipment.service;

import ba.edu.ecommerce_pracenje.customer.repository.CustomerRepository;
import ba.edu.ecommerce_pracenje.order.entity.CustomerOrder;
import ba.edu.ecommerce_pracenje.order.repository.CustomerOrderRepository;
import ba.edu.ecommerce_pracenje.returns.repository.ReturnRequestRepository;
import ba.edu.ecommerce_pracenje.returns.entity.ReturnRequest;
import ba.edu.ecommerce_pracenje.shipment.entity.Shipment;
import ba.edu.ecommerce_pracenje.shipment.repository.ShipmentRepository;
import ba.edu.ecommerce_pracenje.shipment.repository.TrackingEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Optional;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.*;

class ShipmentServiceReturnTest {
    @Test
    void purchasingReturnLabelMovesRequestToLabelGenerated() throws Exception {
        ShipmentRepository shipments = mock(ShipmentRepository.class);
        ReturnRequestRepository returnRequests = mock(ReturnRequestRepository.class);
        EasyPostClient easyPost = mock(EasyPostClient.class);
        CustomerOrder order = mock(CustomerOrder.class);
        Shipment shipment = new Shipment();
        shipment.setOrder(order);
        shipment.setEasyPostShipmentId("shp_return");
        shipment.setStatus("RATES_AVAILABLE");
        shipment.setReturn(true);
        ReflectionTestUtils.setField(shipment, "id", 42L);
        ReturnRequest request = mock(ReturnRequest.class);
        when(shipments.findById(42L)).thenReturn(Optional.of(shipment));
        when(shipments.save(any(Shipment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(returnRequests.findByReturnShipment_Id(42L)).thenReturn(Optional.of(request));
        ObjectMapper mapper = new ObjectMapper();
        when(easyPost.retrieve("shp_return")).thenReturn(mapper.readTree("""
                {"rates":[{"id":"rate-1"}]}
                """));
        when(easyPost.buy("shp_return", "rate-1")).thenReturn(mapper.readTree("""
                {
                  "tracking_code":"TRACK-RETURN",
                  "tracker":{"id":"trk-return","status":"pre_transit"},
                  "postage_label":{"label_url":"https://labels.easypost.com/return.png"},
                  "selected_rate":{"carrier":"USPS","service":"Priority"}
                }
                """));

        ShipmentService service = new ShipmentService(
                shipments,
                mock(TrackingEventRepository.class),
                mock(CustomerOrderRepository.class),
                mock(CustomerRepository.class),
                easyPost,
                returnRequests);

        service.buy(42L, "rate-1");

        verify(request).setStatus("LABEL_GENERATED");
        verify(request).setProcessedAt(any(LocalDateTime.class));
        verify(returnRequests).save(request);
    }

    @Test
    void returnReversesOriginalAddressesMarksReturnAndBuysCheapestRate() throws Exception {
        ShipmentRepository shipments = mock(ShipmentRepository.class);
        EasyPostClient easyPost = mock(EasyPostClient.class);
        CustomerOrder order = mock(CustomerOrder.class);
        Shipment original = mock(Shipment.class);
        Shipment returnShipment = new Shipment();
        returnShipment.setOrder(order);
        returnShipment.setEasyPostShipmentId("shp_return");
        returnShipment.setStatus("RATES_AVAILABLE");
        ReflectionTestUtils.setField(returnShipment, "id", 42L);
        when(order.getShippingCity()).thenReturn("Mountain View");
        when(original.getOrder()).thenReturn(order);
        when(original.getEasyPostShipmentId()).thenReturn("shp_original");
        when(original.getId()).thenReturn(7L);
        when(shipments.save(any(Shipment.class))).thenReturn(returnShipment);
        when(shipments.findById(42L)).thenReturn(Optional.of(returnShipment));

        ObjectMapper mapper = new ObjectMapper();
        var originalRemote = mapper.readTree("""
                {
                  "from_address": {
                    "name": "EasyShip",
                    "street1": "417 Montgomery Street",
                    "city": "San Francisco",
                    "state": "CA",
                    "zip": "94104",
                    "country": "US"
                  },
                  "to_address": {
                    "name": "Customer",
                    "street1": "1600 Amphitheatre Pkwy",
                    "city": "Mountain View",
                    "state": "CA",
                    "zip": "94043",
                    "country": "US"
                  },
                  "parcel": {
                    "weight": 16,
                    "length": 10,
                    "width": 8,
                    "height": 4
                  }
                }
                """);
        var ratesRemote = mapper.readTree("""
                {
                  "id": "shp_return",
                  "rates": [
                    {"id": "rate-expensive", "carrier": "UPS", "service": "Ground", "rate": "12.00"},
                    {"id": "rate-cheapest", "carrier": "USPS", "service": "Priority", "rate": "3.25"}
                  ]
                }
                """);
        var boughtRemote = mapper.readTree("""
                {
                  "tracking_code": "9400111899223856928490",
                  "tracker": {
                    "id": "trk_return",
                    "public_url": "https://track.easypost.com/test",
                    "status": "pre_transit"
                  },
                  "postage_label": {"label_url": "https://labels.easypost.com/test.png"},
                  "selected_rate": {"carrier": "USPS", "service": "Priority"}
                }
                """);
        when(easyPost.retrieve("shp_original")).thenReturn(originalRemote);
        when(easyPost.createShipment(anyMap())).thenReturn(ratesRemote);
        when(easyPost.retrieve("shp_return")).thenReturn(ratesRemote);
        when(easyPost.buy("shp_return", "rate-cheapest")).thenReturn(boughtRemote);

        ShipmentService service = new ShipmentService(
                shipments,
                mock(TrackingEventRepository.class),
                mock(CustomerOrderRepository.class),
                mock(CustomerRepository.class),
                easyPost,
                mock(ReturnRequestRepository.class));

        service.createAndBuyReturn(original);

        var payloadCaptor = org.mockito.ArgumentCaptor.forClass(Map.class);
        verify(easyPost).createShipment(payloadCaptor.capture());
        Map<?, ?> payload = payloadCaptor.getValue();
        Map<?, ?> fromAddress = (Map<?, ?>) payload.get("from_address");
        Map<?, ?> toAddress = (Map<?, ?>) payload.get("to_address");
        assertEquals("1600 Amphitheatre Pkwy", fromAddress.get("street1"));
        assertEquals("417 Montgomery Street", toAddress.get("street1"));
        assertEquals(Boolean.TRUE, payload.get("is_return"));
        verify(easyPost).buy("shp_return", "rate-cheapest");
    }
}
