package ba.edu.ecommerce_pracenje.shipment.service;

import ba.edu.ecommerce_pracenje.customer.entity.Customer;
import ba.edu.ecommerce_pracenje.customer.repository.CustomerRepository;
import ba.edu.ecommerce_pracenje.order.entity.CustomerOrder;
import ba.edu.ecommerce_pracenje.order.repository.CustomerOrderRepository;
import ba.edu.ecommerce_pracenje.returns.repository.ReturnRequestRepository;
import ba.edu.ecommerce_pracenje.shipment.dto.CreateShipmentRequest;
import ba.edu.ecommerce_pracenje.shipment.entity.Shipment;
import ba.edu.ecommerce_pracenje.shipment.repository.ShipmentRepository;
import ba.edu.ecommerce_pracenje.shipment.repository.TrackingEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.*;

class ShipmentServiceAddressTest {
    private final CustomerOrderRepository orders = mock(CustomerOrderRepository.class);
    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final ShipmentRepository shipments = mock(ShipmentRepository.class);
    private final EasyPostClient easyPost = mock(EasyPostClient.class);
    private final ShipmentService service = createService();

    @Test
    void shipmentUsesOrderShippingAddressAndNormalizesState() throws Exception {
        CustomerOrder order = order("ca");
        when(orders.findById(2L)).thenReturn(Optional.of(order));
        when(customers.findById(7L)).thenReturn(Optional.of(customer()));
        when(shipments.save(any(Shipment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var remoteShipment = new ObjectMapper().readTree("{\"id\":\"shp_test\",\"rates\":[]}");

        doAnswer(invocation -> {
            Map<?, ?> payload = invocation.getArgument(0);
            Map<?, ?> toAddress = (Map<?, ?>) payload.get("to_address");
            assertEquals("1600 Amphitheatre Pkwy", toAddress.get("street1"));
            assertEquals("Mountain View", toAddress.get("city"));
            assertEquals("CA", toAddress.get("state"));
            assertEquals("94043", toAddress.get("zip"));
            assertEquals("US", toAddress.get("country"));
            return remoteShipment;
        }).when(easyPost).createShipment(anyMap());

        service.create(new CreateShipmentRequest(
                2L,
                BigDecimal.valueOf(16),
                BigDecimal.TEN,
                BigDecimal.valueOf(8),
                BigDecimal.valueOf(4)));

        verify(easyPost).createShipment(anyMap());
    }

    @Test
    void usOrderWithoutStateIsRejectedBeforeCallingEasyPost() {
        when(orders.findById(2L)).thenReturn(Optional.of(order(null)));
        when(customers.findById(7L)).thenReturn(Optional.of(customer()));

        assertThrows(IllegalArgumentException.class, () -> service.create(new CreateShipmentRequest(
                2L,
                BigDecimal.valueOf(16),
                BigDecimal.TEN,
                BigDecimal.valueOf(8),
                BigDecimal.valueOf(4))));

        verifyNoInteractions(easyPost);
    }

    @Test
    void bosniaDomesticShipmentsUseLocalRatesAndOrderParcelData() {
        CustomerOrder order = order(null);
        order.setShippingCountry("BA");
        order.setShippingCity("Zenica");
        order.setShippingStreet("Titova 24");
        order.setShippingPostalCode("72000");
        order.setShippingPhone("061123456");
        order.setShippingState("CA");
        order.setWeightOunces(BigDecimal.valueOf(16));
        order.setLengthInches(BigDecimal.TEN);
        order.setWidthInches(BigDecimal.valueOf(8));
        order.setHeightInches(BigDecimal.valueOf(4));
        when(orders.findById(2L)).thenReturn(Optional.of(order));
        when(customers.findById(7L)).thenReturn(Optional.of(customer()));
        when(shipments.save(any(Shipment.class))).thenAnswer(invocation -> {
            Shipment shipment = invocation.getArgument(0);
            ReflectionTestUtils.setField(shipment, "id", 72L);
            return shipment;
        });
        ReflectionTestUtils.setField(service, "senderStreet", "Titova 24");
        ReflectionTestUtils.setField(service, "senderCity", "Zenica");
        ReflectionTestUtils.setField(service, "senderState", "");
        ReflectionTestUtils.setField(service, "senderZip", "72000");
        ReflectionTestUtils.setField(service, "senderCountry", "BA");
        ReflectionTestUtils.setField(service, "senderPhone", "061123456");

        var result = service.create(new CreateShipmentRequest(2L, null, null, null, null));

        assertEquals(3, ((java.util.List<?>) result.get("rates")).size());
        verifyNoInteractions(easyPost);
    }

    private ShipmentService createService() {
        ShipmentService shipmentService = new ShipmentService(
                shipments,
                mock(TrackingEventRepository.class),
                orders,
                customers,
                easyPost,
                mock(ReturnRequestRepository.class));
        ReflectionTestUtils.setField(shipmentService, "senderName", "EasyShip");
        ReflectionTestUtils.setField(shipmentService, "senderStreet", "417 Montgomery Street");
        ReflectionTestUtils.setField(shipmentService, "senderCity", "San Francisco");
        ReflectionTestUtils.setField(shipmentService, "senderState", "CA");
        ReflectionTestUtils.setField(shipmentService, "senderZip", "94104");
        ReflectionTestUtils.setField(shipmentService, "senderCountry", "US");
        ReflectionTestUtils.setField(shipmentService, "senderPhone", "4155550100");
        return shipmentService;
    }

    private CustomerOrder order(String state) {
        CustomerOrder order = new CustomerOrder();
        order.setCustomer(customer());
        order.setShippingName("Test Customer");
        order.setShippingStreet("1600 Amphitheatre Pkwy");
        order.setShippingCity("Mountain View");
        order.setShippingState(state);
        order.setShippingPostalCode("94043");
        order.setShippingCountry("US");
        return order;
    }

    private Customer customer() {
        Customer customer = new Customer();
        customer.setId(7L);
        customer.setEmail("test@example.com");
        customer.setPhone("4155550100");
        return customer;
    }
}
