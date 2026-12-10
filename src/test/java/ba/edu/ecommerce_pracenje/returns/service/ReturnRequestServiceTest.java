package ba.edu.ecommerce_pracenje.returns.service;

import ba.edu.ecommerce_pracenje.order.entity.CustomerOrder;
import ba.edu.ecommerce_pracenje.order.repository.CustomerOrderRepository;
import ba.edu.ecommerce_pracenje.customer.entity.Customer;
import ba.edu.ecommerce_pracenje.notification.service.AdminNotificationService;
import ba.edu.ecommerce_pracenje.returns.dto.CreateReturnRequest;
import ba.edu.ecommerce_pracenje.returns.repository.ReturnRequestRepository;
import ba.edu.ecommerce_pracenje.returns.entity.ReturnRequest;
import ba.edu.ecommerce_pracenje.shipment.dto.ShipmentResponse;
import ba.edu.ecommerce_pracenje.shipment.entity.Shipment;
import ba.edu.ecommerce_pracenje.shipment.entity.TrackingEvent;
import ba.edu.ecommerce_pracenje.shipment.repository.ShipmentRepository;
import ba.edu.ecommerce_pracenje.shipment.repository.TrackingEventRepository;
import ba.edu.ecommerce_pracenje.shipment.service.ShipmentService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class ReturnRequestServiceTest {
    @Test
    void rejectsReturnForAnOrderWithoutDeliveredShipment() {
        CustomerOrderRepository orders = mock(CustomerOrderRepository.class);
        ShipmentRepository shipments = mock(ShipmentRepository.class);
        ReturnRequestRepository returnRequests = mock(ReturnRequestRepository.class);
        TrackingEventRepository trackingEvents = mock(TrackingEventRepository.class);
        when(orders.findById(1L)).thenReturn(Optional.of(new CustomerOrder()));
        when(shipments.findByOrder_IdAndIsReturnFalse(null)).thenReturn(List.of());

        ReturnRequestService service = new ReturnRequestService(
                returnRequests,
                orders,
                shipments,
                mock(ShipmentService.class),
                trackingEvents,
                mock(AdminNotificationService.class));

        assertThrows(
                ResponseStatusException.class,
                () -> service.create(new CreateReturnRequest(1L, "Damaged item")));
        verifyNoInteractions(returnRequests);
    }

    @Test
    void adminApprovalBuysTheReturnLabelAndUpdatesTheRequest() {
        CustomerOrderRepository orders = mock(CustomerOrderRepository.class);
        ShipmentRepository shipments = mock(ShipmentRepository.class);
        ReturnRequestRepository returnRequests = mock(ReturnRequestRepository.class);
        ShipmentService shipmentService = mock(ShipmentService.class);
        CustomerOrder order = mock(CustomerOrder.class);
        Customer customer = mock(Customer.class);
        Shipment original = mock(Shipment.class);
        Shipment returned = mock(Shipment.class);
        when(order.getId()).thenReturn(5L);
        when(order.getCustomer()).thenReturn(customer);
        when(customer.getId()).thenReturn(9L);
        when(original.getId()).thenReturn(3L);
        ReturnRequest request = new ReturnRequest(order, "Damaged item", "Package arrived damaged");
        request.setCustomer(customer);
        request.setOriginalShipment(original);
        ReflectionTestUtils.setField(request, "id", 11L);
        when(returnRequests.findByIdForUpdate(11L)).thenReturn(Optional.of(request));
        when(shipments.findById(22L)).thenReturn(Optional.of(returned));
        when(returnRequests.save(any(ReturnRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(shipmentService.createAndBuyReturn(original)).thenReturn(new ShipmentResponse(
                22L, 5L, "Mountain View", "shp_return", "trk_return",
                "TRACK-RETURN", "https://track.easypost.com/test",
                "https://labels.easypost.com/test.png", "USPS", "Priority",
                "pre_transit", true, 3L, null));
        when(returned.getParentShipment()).thenReturn(original);
        when(returned.getTrackingCode()).thenReturn("TRACK-RETURN");
        when(returned.getTrackingUrl()).thenReturn("https://track.easypost.com/test");
        when(returned.getLabelUrl()).thenReturn("https://labels.easypost.com/test.png");
        when(returned.getCarrier()).thenReturn("USPS");
        when(returned.getStatus()).thenReturn("pre_transit");

        ReturnRequestService service = new ReturnRequestService(
                returnRequests,
                orders,
                shipments,
                shipmentService,
                mock(TrackingEventRepository.class),
                mock(AdminNotificationService.class));

        var result = service.approveAndGenerateReturnLabel(11L);

        assertEquals(3L, result.originalShipmentId());
        assertEquals("Damaged item", result.reason());
        assertEquals("Package arrived damaged", result.notes());
        assertEquals("LABEL_GENERATED", result.status());
        assertEquals("TRACK-RETURN", result.trackingCode());
        assertEquals("https://labels.easypost.com/test.png", result.labelUrl());
        verify(shipmentService).createAndBuyReturn(original);
    }

    @Test
    void rejectsReturnWhenDeliveryWasMoreThanFourteenDaysAgo() {
        CustomerOrderRepository orders = mock(CustomerOrderRepository.class);
        ShipmentRepository shipments = mock(ShipmentRepository.class);
        ReturnRequestRepository returnRequests = mock(ReturnRequestRepository.class);
        TrackingEventRepository trackingEvents = mock(TrackingEventRepository.class);
        Shipment original = mock(Shipment.class);
        CustomerOrder order = mock(CustomerOrder.class);
        when(order.getId()).thenReturn(5L);
        when(orders.findById(5L)).thenReturn(Optional.of(order));
        when(original.getId()).thenReturn(3L);
        when(original.getStatus()).thenReturn("delivered");
        when(shipments.findByOrder_IdAndIsReturnFalse(5L)).thenReturn(List.of(original));
        TrackingEvent deliveredEvent = mock(TrackingEvent.class);
        when(deliveredEvent.getStatus()).thenReturn("delivered");
        when(deliveredEvent.getEventDate()).thenReturn(LocalDateTime.now().minusDays(15));
        when(trackingEvents.findByShipment_IdOrderByEventDateAsc(3L)).thenReturn(List.of(deliveredEvent));

        ReturnRequestService service = new ReturnRequestService(
                returnRequests,
                orders,
                shipments,
                mock(ShipmentService.class),
                trackingEvents,
                mock(AdminNotificationService.class));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(new CreateReturnRequest(5L, "Changed mind", null)));

        assertEquals(409, exception.getStatusCode().value());
        verifyNoInteractions(returnRequests);
    }

    @Test
    void customerRequestStoresDeliveryAndSetsOrderStatus() {
        CustomerOrderRepository orders = mock(CustomerOrderRepository.class);
        ShipmentRepository shipments = mock(ShipmentRepository.class);
        ReturnRequestRepository returnRequests = mock(ReturnRequestRepository.class);
        TrackingEventRepository trackingEvents = mock(TrackingEventRepository.class);
        AdminNotificationService notifications = mock(AdminNotificationService.class);
        CustomerOrder order = mock(CustomerOrder.class);
        Customer customer = mock(Customer.class);
        Shipment original = mock(Shipment.class);
        TrackingEvent deliveredEvent = mock(TrackingEvent.class);
        ShipmentService shipmentService = mock(ShipmentService.class);
        when(orders.findById(5L)).thenReturn(Optional.of(order));
        when(order.getId()).thenReturn(5L);
        when(order.getCustomer()).thenReturn(customer);
        when(customer.getId()).thenReturn(9L);
        when(original.getId()).thenReturn(3L);
        when(original.getOrder()).thenReturn(order);
        when(original.getStatus()).thenReturn("delivered");
        when(shipments.findByOrder_IdAndIsReturnFalse(5L)).thenReturn(List.of(original));
        when(deliveredEvent.getStatus()).thenReturn("delivered");
        when(deliveredEvent.getEventDate()).thenReturn(LocalDateTime.now().minusDays(13));
        when(trackingEvents.findByShipment_IdOrderByEventDateAsc(3L)).thenReturn(List.of(deliveredEvent));
        when(returnRequests.findByOrder_IdOrderByRequestedAtDesc(5L)).thenReturn(List.of());
        when(returnRequests.save(any(ReturnRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReturnRequestService service = new ReturnRequestService(
                returnRequests,
                orders,
                shipments,
                shipmentService,
                trackingEvents,
                notifications);
        var result = service.create(
                new CreateReturnRequest(5L, "Damaged item", "Outer box torn"),
                9L);

        assertEquals("REQUESTED", result.status());
        assertEquals(9L, result.customerId());
        assertEquals(3L, result.originalShipmentId());
        assertEquals("Outer box torn", result.notes());
        verify(order).setStatus("RETURN_REQUESTED");
        verify(orders).save(order);
        verify(notifications).create(
                eq("Return requested"),
                argThat(message -> message.contains("order #5") && message.contains("Damaged item")),
                eq("RETURN"),
                eq(5L));
        verifyNoInteractions(shipmentService);
    }
}
