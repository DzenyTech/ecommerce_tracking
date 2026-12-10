package ba.edu.ecommerce_pracenje.auth.service;

import ba.edu.ecommerce_pracenje.auth.entity.UserRole;

public record SessionPrincipal(
        Long id,
        String fullName,
        String email,
        UserRole role,
        Long customerId) {
}
