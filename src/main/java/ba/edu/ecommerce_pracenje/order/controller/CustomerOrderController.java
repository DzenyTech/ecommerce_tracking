
package ba.edu.ecommerce_pracenje.order.controller;

import ba.edu.ecommerce_pracenje.auth.entity.UserRole;
import ba.edu.ecommerce_pracenje.auth.service.AuthService;
import ba.edu.ecommerce_pracenje.auth.service.SessionPrincipal;
import ba.edu.ecommerce_pracenje.order.dto.CreateOrderRequest;
import ba.edu.ecommerce_pracenje.order.dto.OrderResponse;
import ba.edu.ecommerce_pracenje.order.service.CustomerOrderService;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class CustomerOrderController {

    private final CustomerOrderService orderService;
    private final AuthService auth;

    public CustomerOrderController(CustomerOrderService orderService, AuthService auth) {
        this.orderService = orderService;
        this.auth = auth;
    }

    @GetMapping
    public List<OrderResponse> getAllOrders(HttpServletRequest request) {
        SessionPrincipal principal = auth.requireAuthenticated(request);
        return principal.role() == UserRole.ADMIN
                ? orderService.getAllOrders()
                : orderService.getOrdersForCustomer(principal.customerId());
    }

    @GetMapping("/{id}")
    public OrderResponse getOrderById(@PathVariable Long id, HttpServletRequest request) {
        SessionPrincipal principal = auth.requireAuthenticated(request);
        return principal.role() == UserRole.ADMIN
                ? orderService.getOrderById(id)
                : orderService.getOrderByIdForCustomer(id, principal.customerId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            HttpServletRequest servletRequest) {
        SessionPrincipal principal = auth.requireAuthenticated(servletRequest);
        boolean userOrder = principal.role() == UserRole.USER;
        Long customerId = userOrder ? principal.customerId() : request.getCustomerId();
        return orderService.createOrder(request, customerId, userOrder);
    }
}
