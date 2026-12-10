
package ba.edu.ecommerce_pracenje.order.service;

import ba.edu.ecommerce_pracenje.common.exception.ResourceNotFoundException;
import ba.edu.ecommerce_pracenje.customer.entity.Customer;
import ba.edu.ecommerce_pracenje.customer.repository.CustomerRepository;
import ba.edu.ecommerce_pracenje.order.dto.*;
import ba.edu.ecommerce_pracenje.order.entity.CustomerOrder;
import ba.edu.ecommerce_pracenje.order.entity.OrderItem;
import ba.edu.ecommerce_pracenje.order.repository.CustomerOrderRepository;
import ba.edu.ecommerce_pracenje.order.repository.OrderItemRepository;
import ba.edu.ecommerce_pracenje.notification.service.AdminNotificationService;
import ba.edu.ecommerce_pracenje.product.entity.Product;
import ba.edu.ecommerce_pracenje.product.repository.ProductRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class CustomerOrderService {

    private final CustomerOrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final AdminNotificationService notifications;

    public CustomerOrderService(
            CustomerOrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            AdminNotificationService notifications) {

        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.notifications = notifications;
    }
    @PersistenceContext
    private EntityManager entityManager;
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        return createOrder(request, request.getCustomerId(), false);
    }

    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request, Long customerId, boolean requireParcel) {
        if (customerId == null) {
            throw new IllegalArgumentException("A customer account is required to create an order.");
        }
        if (requireParcel && (request.getWeightOunces() == null
                || request.getLengthInches() == null
                || request.getWidthInches() == null
                || request.getHeightInches() == null)) {
            throw new IllegalArgumentException("Weight and all package dimensions are required.");
        }

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Customer not found"));

        CustomerOrder order = new CustomerOrder();

        order.setCustomer(customer);
        order.setStatus("PENDING");

        order.setShippingName(request.getShippingName());
        order.setShippingPhone(request.getShippingPhone() == null || request.getShippingPhone().isBlank()
                ? customer.getPhone()
                : request.getShippingPhone().trim());
        order.setShippingStreet(request.getShippingStreet());
        order.setShippingCity(request.getShippingCity());
        String shippingCountry = request.getShippingCountry() == null
                || request.getShippingCountry().isBlank()
                ? "BA"
                : request.getShippingCountry().trim().toUpperCase(java.util.Locale.ROOT);
        order.setShippingState("BA".equals(shippingCountry) ? null : request.getShippingState());
        String postalCode = request.getShippingPostalCode().trim();
        if ("BA".equals(shippingCountry) && !postalCode.matches("\\d{5}")) {
            throw new IllegalArgumentException("Bosnia and Herzegovina postal codes must contain five digits.");
        }
        order.setShippingPostalCode(postalCode);
        order.setShippingCountry(shippingCountry);
        order.setWeightOunces(request.getWeightOunces());
        order.setLengthInches(request.getLengthInches());
        order.setWidthInches(request.getWidthInches());
        order.setHeightInches(request.getHeightInches());

        BigDecimal totalAmount = BigDecimal.ZERO;

        List<OrderItem> orderItems = new ArrayList<>();
        Set<Long> usedProductIds = new HashSet<>();

        for (OrderItemRequest itemRequest : request.getItems()) {

            Long productId = itemRequest.getProductId();

            if (!usedProductIds.add(productId)) {
                throw new IllegalArgumentException(
                        "A product cannot appear twice in the same order: " + productId);
            }

            Product product = productRepository.findById(productId)
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Product not found: " + productId));

            if (!Boolean.TRUE.equals(product.getIsActive())) {
                throw new IllegalArgumentException(
                        "Product is not active: " + product.getName());
            }

            BigDecimal unitPrice = product.getPrice();

            BigDecimal subtotal = unitPrice.multiply(
                    BigDecimal.valueOf(itemRequest.getQuantity()));

            totalAmount = totalAmount.add(subtotal);

            OrderItem orderItem = new OrderItem();

            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setQuantity(itemRequest.getQuantity());
            orderItem.setUnitPrice(unitPrice);

            orderItems.add(orderItem);
        }

        order.setTotalAmount(totalAmount);

        CustomerOrder savedOrder = orderRepository.save(order);

        orderItemRepository.saveAll(orderItems);

        orderRepository.flush();

        entityManager.refresh(savedOrder);
        notifications.create(
                "New order received",
                "Order #" + savedOrder.getId() + " was placed by " + customer.getFirstName() + " "
                        + customer.getLastName() + ".",
                "ORDER",
                savedOrder.getId());

        return mapToResponse(savedOrder, orderItems);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {

        return orderRepository.findAll()
                .stream()
                .map(order -> mapToResponse(
                        order,
                        orderItemRepository.findByOrder_Id(order.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersForCustomer(Long customerId) {
        return orderRepository.findByCustomer_IdOrderByCreatedAtDesc(customerId).stream()
                .map(order -> mapToResponse(order, orderItemRepository.findByOrder_Id(order.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {

        CustomerOrder order = orderRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        List<OrderItem> items = orderItemRepository.findByOrder_Id(id);

        return mapToResponse(order, items);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderByIdForCustomer(Long id, Long customerId) {
        CustomerOrder order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if (!order.getCustomer().getId().equals(customerId)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN,
                    "You can only view your own orders.");
        }
        return mapToResponse(order, orderItemRepository.findByOrder_Id(id));
    }

    private OrderResponse mapToResponse(
            CustomerOrder order,
            List<OrderItem> orderItems) {

        List<OrderItemResponse> itemResponses = orderItems.stream()
                .map(item -> {

                    BigDecimal subtotal = item.getUnitPrice()
                            .multiply(BigDecimal.valueOf(item.getQuantity()));

                    return new OrderItemResponse(
                            item.getProduct().getId(),
                            item.getProduct().getName(),
                            item.getQuantity(),
                            item.getUnitPrice(),
                            subtotal
                    );
                })
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getCustomer().getId(),
                order.getCustomer().getFirstName() + " " + order.getCustomer().getLastName(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getShippingName(),
                order.getShippingPhone(),
                order.getShippingStreet(),
                order.getShippingCity(),
                order.getShippingState(),
                order.getShippingPostalCode(),
                order.getShippingCountry(),
                order.getWeightOunces(),
                order.getLengthInches(),
                order.getWidthInches(),
                order.getHeightInches(),
                order.getCreatedAt(),
                itemResponses
        );
    }
}
