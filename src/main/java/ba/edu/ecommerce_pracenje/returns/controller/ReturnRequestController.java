package ba.edu.ecommerce_pracenje.returns.controller;

import ba.edu.ecommerce_pracenje.auth.entity.UserRole;
import ba.edu.ecommerce_pracenje.auth.service.AuthService;
import ba.edu.ecommerce_pracenje.auth.service.SessionPrincipal;
import ba.edu.ecommerce_pracenje.returns.dto.CreateReturnRequest;
import ba.edu.ecommerce_pracenje.returns.dto.ReturnRequestResponse;
import ba.edu.ecommerce_pracenje.shipment.dto.ShipmentResponse;
import ba.edu.ecommerce_pracenje.returns.service.ReturnRequestService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
@RestController
@RequestMapping("/api/returns")
public class ReturnRequestController {
    private final ReturnRequestService service;
    private final AuthService auth;

    public ReturnRequestController(ReturnRequestService service, AuthService auth) {
        this.service = service;
        this.auth = auth;
    }

    @GetMapping
    public List<ReturnRequestResponse> all(HttpServletRequest request) {
        SessionPrincipal principal = auth.requireAuthenticated(request);
        return principal.role() == UserRole.ADMIN
                ? service.all()
                : service.allForCustomer(principal.customerId());
    }

    @GetMapping("/original-shipments")
    public List<ShipmentResponse> originalShipments(HttpServletRequest request) {
        SessionPrincipal principal = auth.requireAuthenticated(request);
        return service.originalShipments(
                principal.role() == UserRole.ADMIN ? null : principal.customerId());
    }

    @GetMapping("/{id}")
    public ReturnRequestResponse get(@PathVariable Long id, HttpServletRequest request) {
        SessionPrincipal principal = auth.requireAuthenticated(request);
        return principal.role() == UserRole.ADMIN
                ? service.get(id)
                : service.getForCustomer(id, principal.customerId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReturnRequestResponse create(
            @Valid @RequestBody CreateReturnRequest request,
            HttpServletRequest servletRequest) {
        SessionPrincipal principal = auth.requireRole(servletRequest, UserRole.USER);
        return service.create(request, principal.customerId());
    }

    @PostMapping("/{id}/approve")
    public ReturnRequestResponse approve(
            @PathVariable Long id,
            HttpServletRequest servletRequest) {
        auth.requireRole(servletRequest, UserRole.ADMIN);
        return service.approveAndCreateReturnShipment(id);
    }

    @PostMapping("/{id}/reject")
    public ReturnRequestResponse reject(@PathVariable Long id, HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        return service.reject(id);
    }
}
