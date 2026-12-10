package ba.edu.ecommerce_pracenje.shipment.controller;

import ba.edu.ecommerce_pracenje.auth.entity.UserRole;
import ba.edu.ecommerce_pracenje.auth.service.AuthService;
import ba.edu.ecommerce_pracenje.auth.service.SessionPrincipal;
import ba.edu.ecommerce_pracenje.shipment.dto.*;
import ba.edu.ecommerce_pracenje.shipment.service.ShipmentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/shipments")
public class ShipmentController {
    private final ShipmentService service;
    private final AuthService auth;

    public ShipmentController(ShipmentService service, AuthService auth) {
        this.service = service;
        this.auth = auth;
    }

    @GetMapping
    public List<ShipmentResponse> all(HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        return service.all();
    }

    @GetMapping("/{id}")
    public ShipmentResponse get(@PathVariable Long id, HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        return service.get(id);
    }

    @GetMapping(value = "/{id}/label", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> localLabel(@PathVariable Long id, HttpServletRequest request) {
        SessionPrincipal principal = auth.requireAuthenticated(request);
        Long customerId = principal.role() == UserRole.ADMIN ? null : principal.customerId();
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(service.localTrackingDocument(id, customerId, true));
    }

    @GetMapping(value = "/{id}/track", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> localTracking(@PathVariable Long id, HttpServletRequest request) {
        SessionPrincipal principal = auth.requireAuthenticated(request);
        Long customerId = principal.role() == UserRole.ADMIN ? null : principal.customerId();
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(service.localTrackingDocument(id, customerId, false));
    }

    @GetMapping("/{id}/rates")
    public Map<String, Object> rates(@PathVariable Long id, HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        return service.rates(id);
    }

    @GetMapping("/by-order/{orderId}")
    public List<ShipmentResponse> byOrder(@PathVariable Long orderId, HttpServletRequest request) {
        SessionPrincipal principal = auth.requireAuthenticated(request);
        return principal.role() == UserRole.ADMIN
                ? service.byOrder(orderId)
                : service.byOrderForCustomer(orderId, principal.customerId());
    }

    @GetMapping("/tracking/{code}")
    public ShipmentResponse byTrackingCode(@PathVariable String code, HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        return service.byTrackingCode(code);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> create(
            @Valid @RequestBody CreateShipmentRequest request,
            HttpServletRequest servletRequest) {
        auth.requireRole(servletRequest, UserRole.ADMIN);
        return service.create(request);
    }

    @PostMapping("/{id}/buy")
    public ShipmentResponse buy(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        String rateId = body.get("rateId");
        if (rateId == null || rateId.isBlank()) {
            throw new IllegalArgumentException("rateId is required");
        }
        return service.buy(id, rateId);
    }

    @PostMapping("/{id}/refresh")
    public List<TrackingEventResponse> refresh(@PathVariable Long id, HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        return service.refresh(id);
    }

    @PostMapping("/{id}/test-tracker")
    public ShipmentResponse testTracker(
            @PathVariable Long id,
            @Valid @RequestBody CreateTestTrackerRequest request,
            HttpServletRequest servletRequest) {
        auth.requireRole(servletRequest, UserRole.ADMIN);
        return service.createTestTracker(id, request.carrier(), request.trackingCode());
    }

    @GetMapping("/{id}/events")
    public List<TrackingEventResponse> events(@PathVariable Long id, HttpServletRequest request) {
        SessionPrincipal principal = auth.requireAuthenticated(request);
        return principal.role() == UserRole.ADMIN
                ? service.history(id)
                : service.historyForCustomer(id, principal.customerId());
    }
}
