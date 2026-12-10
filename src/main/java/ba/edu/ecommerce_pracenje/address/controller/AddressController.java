
package ba.edu.ecommerce_pracenje.address.controller;

import ba.edu.ecommerce_pracenje.auth.entity.UserRole;
import ba.edu.ecommerce_pracenje.auth.service.AuthService;
import ba.edu.ecommerce_pracenje.address.dto.AddressResponse;
import ba.edu.ecommerce_pracenje.address.dto.CreateAddressRequest;
import ba.edu.ecommerce_pracenje.address.service.AddressService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
public class AddressController {

    private final AddressService addressService;
    private final AuthService auth;

    public AddressController(AddressService addressService, AuthService auth) {
        this.addressService = addressService;
        this.auth = auth;
    }

    @GetMapping
    public ResponseEntity<List<AddressResponse>> getAllAddresses(HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        return ResponseEntity.ok(addressService.getAllAddresses());
    }

    @GetMapping("/{id}")
    public ResponseEntity<AddressResponse> getAddressById(
            @PathVariable Long id,
            HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);

        return ResponseEntity.ok(addressService.getAddressById(id));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<AddressResponse>> getAddressesByCustomerId(
            @PathVariable Long customerId,
            HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);

        return ResponseEntity.ok(
                addressService.getAddressesByCustomerId(customerId)
        );
    }

    @PostMapping
    public ResponseEntity<AddressResponse> createAddress(
            @Valid @RequestBody CreateAddressRequest request,
            HttpServletRequest servletRequest) {
        auth.requireRole(servletRequest, UserRole.ADMIN);

        AddressResponse response = addressService.createAddress(request);

        return ResponseEntity.status(201).body(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAddress(@PathVariable Long id, HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);

        addressService.deleteAddress(id);

        return ResponseEntity.noContent().build();
    }
}
