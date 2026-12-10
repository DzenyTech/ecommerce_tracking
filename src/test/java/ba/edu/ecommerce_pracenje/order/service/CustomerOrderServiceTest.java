package ba.edu.ecommerce_pracenje.order.service;

import ba.edu.ecommerce_pracenje.customer.entity.Customer;
import ba.edu.ecommerce_pracenje.customer.repository.CustomerRepository;
import ba.edu.ecommerce_pracenje.notification.service.AdminNotificationService;
import ba.edu.ecommerce_pracenje.order.dto.CreateOrderRequest;
import ba.edu.ecommerce_pracenje.order.dto.OrderItemRequest;
import ba.edu.ecommerce_pracenje.order.entity.CustomerOrder;
import ba.edu.ecommerce_pracenje.order.repository.CustomerOrderRepository;
import ba.edu.ecommerce_pracenje.order.repository.OrderItemRepository;
import ba.edu.ecommerce_pracenje.product.entity.Product;
import ba.edu.ecommerce_pracenje.product.repository.ProductRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CustomerOrderServiceTest {
    @Test
    void createsBaOrderFromSessionCustomerWithPackageDetailsAndAdminNotification() {
        CustomerOrderRepository orders = mock(CustomerOrderRepository.class);
        OrderItemRepository orderItems = mock(OrderItemRepository.class);
        CustomerRepository customers = mock(CustomerRepository.class);
        ProductRepository products = mock(ProductRepository.class);
        AdminNotificationService notifications = mock(AdminNotificationService.class);
        Customer customer = new Customer();
        customer.setId(1L);
        customer.setFirstName("Demo");
        customer.setLastName("Customer");
        customer.setEmail("demo@example.com");
        customer.setPhone("+38761123456");
        Product product = new Product();
        product.setName("Test product");
        product.setPrice(new BigDecimal("12.50"));
        product.setIsActive(true);
        ReflectionTestUtils.setField(product, "id", 7L);
        when(customers.findById(1L)).thenReturn(Optional.of(customer));
        when(products.findById(7L)).thenReturn(Optional.of(product));
        when(orders.save(any(CustomerOrder.class))).thenAnswer(invocation -> {
            CustomerOrder order = invocation.getArgument(0);
            ReflectionTestUtils.setField(order, "id", 42L);
            return order;
        });
        when(orderItems.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        CustomerOrderService service = new CustomerOrderService(
                orders, orderItems, customers, products, notifications);
        ReflectionTestUtils.setField(service, "entityManager", mock(EntityManager.class));

        var response = service.createOrder(orderRequest(), 1L, true);

        assertEquals(1L, response.getCustomerId());
        assertEquals("PENDING", response.getStatus());
        assertEquals("BA", response.getShippingCountry());
        assertEquals("+38761123456", response.getShippingPhone());
        assertNull(response.getShippingState());
        assertEquals(new BigDecimal("16"), response.getWeightOunces());
        assertEquals(new BigDecimal("10"), response.getLengthInches());
        assertEquals(new BigDecimal("100.00"), response.getTotalAmount());
        verify(notifications).create(
                eq("New order received"),
                contains("Order #42"),
                eq("ORDER"),
                eq(42L));
    }

    @Test
    void customerOrderRequiresEveryPackageMeasurement() {
        CreateOrderRequest request = orderRequest();
        request.setHeightInches(null);
        CustomerOrderService service = new CustomerOrderService(
                mock(CustomerOrderRepository.class),
                mock(OrderItemRepository.class),
                mock(CustomerRepository.class),
                mock(ProductRepository.class),
                mock(AdminNotificationService.class));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createOrder(request, 1L, true));
    }

    private CreateOrderRequest orderRequest() {
        CreateOrderRequest request = new CreateOrderRequest();
        request.setCustomerId(999L);
        request.setShippingName("Demo Customer");
        request.setShippingStreet("Titova 24");
        request.setShippingCity("Zenica");
        request.setShippingPostalCode("72000");
        request.setItems(List.of(item(7L, 8)));
        request.setWeightOunces(new BigDecimal("16"));
        request.setLengthInches(new BigDecimal("10"));
        request.setWidthInches(new BigDecimal("8"));
        request.setHeightInches(new BigDecimal("4"));
        return request;
    }

    private OrderItemRequest item(Long productId, int quantity) {
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(productId);
        item.setQuantity(quantity);
        return item;
    }
}
