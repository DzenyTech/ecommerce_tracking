
package ba.edu.ecommerce_pracenje.customer.controller;

import ba.edu.ecommerce_pracenje.auth.entity.UserRole;
import ba.edu.ecommerce_pracenje.auth.service.AuthService;
import ba.edu.ecommerce_pracenje.customer.dto.CreateCustomerRequest;
import ba.edu.ecommerce_pracenje.customer.dto.CustomerResponse;
import ba.edu.ecommerce_pracenje.customer.service.CustomerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;
    private final AuthService auth;

    public CustomerController(CustomerService customerService, AuthService auth) {
        this.customerService = customerService;
        this.auth = auth;
    }

    @GetMapping
    public ResponseEntity<List<CustomerResponse>> getAllCustomers(HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        return ResponseEntity.ok(customerService.getAllCustomers());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CustomerResponse> getCustomerById(
            @PathVariable Long id,
            HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        return ResponseEntity.ok(customerService.getCustomerById(id));
    }
    @PostMapping
    public ResponseEntity<CustomerResponse> createCustomer(
            @Valid @RequestBody CreateCustomerRequest request,
            HttpServletRequest servletRequest) {
        auth.requireRole(servletRequest, UserRole.ADMIN);

        CustomerResponse response = customerService.createCustomer(request);

        return ResponseEntity.status(201).body(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCustomer(@PathVariable Long id, HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        customerService.deleteCustomer(id);
        return ResponseEntity.noContent().build();
    }
}
