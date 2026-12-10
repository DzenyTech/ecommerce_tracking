package ba.edu.ecommerce_pracenje.shipment.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateTestTrackerRequest(
        @NotBlank String carrier,
        @NotBlank String trackingCode) {
}
