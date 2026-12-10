package ba.edu.ecommerce_pracenje.auth.dto;

import ba.edu.ecommerce_pracenje.auth.entity.UserAccount;

public record AuthUserResponse(
        Long id,
        String fullName,
        String email,
        String role,
        Long customerId) {

    public static AuthUserResponse from(UserAccount account) {
        return new AuthUserResponse(
                account.getId(),
                account.getFullName(),
                account.getEmail(),
                account.getRole().name(),
                account.getCustomer() == null ? null : account.getCustomer().getId());
    }
}
