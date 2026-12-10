package ba.edu.ecommerce_pracenje.shipment.service;

import ba.edu.ecommerce_pracenje.customer.entity.Customer;
import ba.edu.ecommerce_pracenje.customer.repository.CustomerRepository;
import ba.edu.ecommerce_pracenje.order.entity.CustomerOrder;
import ba.edu.ecommerce_pracenje.order.repository.CustomerOrderRepository;
import ba.edu.ecommerce_pracenje.returns.repository.ReturnRequestRepository;
import ba.edu.ecommerce_pracenje.shipment.entity.Shipment;
import ba.edu.ecommerce_pracenje.shipment.repository.ShipmentRepository;
import ba.edu.ecommerce_pracenje.shipment.repository.TrackingEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class ShipmentServiceCustomerAccessTest {
    private ShipmentRepository shipments;
    private TrackingEventRepository events;
    private CustomerOrderRepository orders;
    private ShipmentService service;

    @BeforeEach
    void setUp() {
        shipments = mock(ShipmentRepository.class);
        events = mock(TrackingEventRepository.class);
        orders = mock(CustomerOrderRepository.class);
        service = new ShipmentService(
                shipments,
                events,
                orders,
                mock(CustomerRepository.class),
                mock(EasyPostClient.class),
                mock(ReturnRequestRepository.class));
    }

    @Test
    void customerCannotReadAnotherCustomersOrderShipments() {
        CustomerOrder order = orderOwnedBy(42L);
        when(orders.findById(7L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.byOrderForCustomer(7L, 99L));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(shipments, never()).findByOrder_Id(7L);
    }

    @Test
    void customerCannotReadAnotherCustomersTrackingHistory() {
        Shipment shipment = mock(Shipment.class);
        CustomerOrder order = orderOwnedBy(42L);
        when(shipment.getOrder()).thenReturn(order);
        when(shipments.findById(5L)).thenReturn(Optional.of(shipment));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.historyForCustomer(5L, 99L));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(events);
    }

    private CustomerOrder orderOwnedBy(Long customerId) {
        CustomerOrder order = mock(CustomerOrder.class);
        Customer customer = mock(Customer.class);
        when(order.getCustomer()).thenReturn(customer);
        when(customer.getId()).thenReturn(customerId);
        return order;
    }

}
