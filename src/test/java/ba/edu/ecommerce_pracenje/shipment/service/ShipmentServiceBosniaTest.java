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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.*;

class ShipmentServiceBosniaTest {
    @Test
    void domesticBaShipmentOffersLocalRatesAndPersistsDemoLabelOnPurchase() {
        Fixture fixture = new Fixture("BA", "Sarajevo", "71000", "061 123 456");
        when(fixture.shipments.save(any(Shipment.class))).thenAnswer(invocation -> {
            Shipment shipment = invocation.getArgument(0);
            if (shipment.getId() == null) {
                ReflectionTestUtils.setField(shipment, "id", 51L);
            }
            fixture.savedShipment = shipment;
            return shipment;
        });
        when(fixture.shipments.findById(51L)).thenAnswer(invocation -> Optional.ofNullable(fixture.savedShipment));
        when(fixture.shipments.findByTrackingCodeIgnoreCase(anyString())).thenReturn(Optional.empty());

        Map<String, Object> created = fixture.service.create(fixture.request());

        assertEquals(3, ((java.util.List<?>) created.get("rates")).size());
        @SuppressWarnings("unchecked")
        java.util.List<Map<String, Object>> rates = (java.util.List<Map<String, Object>>) created.get("rates");
        assertEquals("8.50", rates.get(0).get("rate"));
        assertEquals("BAM", rates.get(0).get("currency"));
        assertEquals("BH Pošta", rates.get(0).get("carrier"));
        verifyNoInteractions(fixture.easyPost);

        var purchased = fixture.service.buy(51L, "LOCAL-51-BH-POSTA");

        assertEquals("BH Pošta", purchased.carrier());
        assertEquals("Brza pošta", purchased.service());
        assertTrue(purchased.trackingCode().matches("BA\\d{12}"));
        assertEquals("/api/shipments/51/label", purchased.labelUrl());
        assertEquals("/api/shipments/51/track", purchased.trackingUrl());
        assertEquals("PRE_TRANSIT", purchased.status());
        assertTrue(fixture.service.localTrackingDocument(51L, null, true)
                .contains("NOT VALID POSTAGE"));
    }

    @Test
    void baSenderAddressIsNormalizedAndDoesNotIncludeStateOrVerificationFlags() throws Exception {
        Fixture fixture = new Fixture("US", "San Francisco", "94104", "+14155550123");
        fixture.setSender("BA", "72000", "061 123 456");
        when(fixture.easyPost.createShipment(anyMap()))
                .thenReturn(new ObjectMapper().readTree("{\"id\":\"shp_test\",\"rates\":[]}"));
        when(fixture.shipments.save(any(Shipment.class))).thenAnswer(invocation -> {
            Shipment shipment = invocation.getArgument(0);
            ReflectionTestUtils.setField(shipment, "id", 52L);
            return shipment;
        });
        org.mockito.ArgumentCaptor<Map<String, Object>> payload =
                org.mockito.ArgumentCaptor.forClass(Map.class);

        fixture.service.create(fixture.request());

        verify(fixture.easyPost).createShipment(payload.capture());
        @SuppressWarnings("unchecked")
        Map<String, Object> fromAddress = (Map<String, Object>) payload.getValue().get("from_address");
        assertEquals("BA", fromAddress.get("country"));
        assertEquals("72000", fromAddress.get("zip"));
        assertEquals("+38761123456", fromAddress.get("phone"));
        assertFalse(fromAddress.containsKey("state"));
        assertFalse(fromAddress.containsKey("verify"));
        assertFalse(fromAddress.containsKey("verify_strict"));
    }

    @Test
    void domesticBaAddressRejectsInvalidPostalCode() {
        Fixture fixture = new Fixture("BA", "Sarajevo", "7100", "+38761123456");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> fixture.service.create(fixture.request()));

        assertTrue(exception.getMessage().contains("five digits"));
        verifyNoInteractions(fixture.easyPost);
    }

    private static final class Fixture {
        private final Customer customer = new Customer();
        private final CustomerOrder order = new CustomerOrder();
        private final EasyPostClient easyPost = mock(EasyPostClient.class);
        private final ShipmentRepository shipments = mock(ShipmentRepository.class);
        private Shipment savedShipment;
        private final ShipmentService service;

        private Fixture(String country, String city, String postalCode, String customerPhone) {
            customer.setId(7L);
            customer.setFirstName("Amina");
            customer.setLastName("Mušić");
            customer.setPhone(customerPhone);
            customer.setEmail("amina@prodavnica.ba");

            ReflectionTestUtils.setField(order, "id", 44L);
            order.setCustomer(customer);
            order.setShippingName("Amina Mušić");
            order.setShippingStreet("Zmaja od Bosne 18");
            order.setShippingCity(city);
            order.setShippingState("US".equals(country) ? "CA" : null);
            order.setShippingPostalCode(postalCode);
            order.setShippingCountry(country);
            order.setShippingPhone(customerPhone);
            order.setWeightOunces(new BigDecimal("16"));
            order.setLengthInches(new BigDecimal("10"));
            order.setWidthInches(new BigDecimal("8"));
            order.setHeightInches(new BigDecimal("4"));

            CustomerOrderRepository orders = mock(CustomerOrderRepository.class);
            when(orders.findById(44L)).thenReturn(Optional.of(order));
            CustomerRepository customers = mock(CustomerRepository.class);
            when(customers.findById(7L)).thenReturn(Optional.of(customer));

            service = new ShipmentService(
                    shipments,
                    mock(TrackingEventRepository.class),
                    orders,
                    customers,
                    easyPost,
                    mock(ReturnRequestRepository.class));
            setSender("BA", "72000", "+38761123456");
        }

        private void setSender(String country, String zip, String phone) {
            ReflectionTestUtils.setField(service, "senderName", "ShopShip");
            ReflectionTestUtils.setField(service, "senderStreet", "Titova 24");
            ReflectionTestUtils.setField(service, "senderCity", "Zenica");
            ReflectionTestUtils.setField(service, "senderState", "");
            ReflectionTestUtils.setField(service, "senderZip", zip);
            ReflectionTestUtils.setField(service, "senderCountry", country);
            ReflectionTestUtils.setField(service, "senderPhone", phone);
            ReflectionTestUtils.setField(service, "senderEmail", "ship@prodavnica.ba");
        }

        private CreateShipmentRequest request() {
            return new CreateShipmentRequest(
                    44L,
                    new BigDecimal("16"),
                    new BigDecimal("10"),
                    new BigDecimal("8"),
                    new BigDecimal("4"));
        }
    }
}
