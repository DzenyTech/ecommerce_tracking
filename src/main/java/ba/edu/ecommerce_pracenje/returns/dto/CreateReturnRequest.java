package ba.edu.ecommerce_pracenje.returns.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateReturnRequest(
        @NotNull Long orderId,
        @NotBlank @Size(max = 2000) String reason,
        @Size(max = 2000) String notes) {
    public CreateReturnRequest(Long orderId, String reason) {
        this(orderId, reason, null);
    }
}
