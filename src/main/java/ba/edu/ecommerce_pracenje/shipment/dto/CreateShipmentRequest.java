package ba.edu.ecommerce_pracenje.shipment.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record CreateShipmentRequest(
        @NotNull Long orderId,
        @DecimalMin("0.1") BigDecimal weightOunces,
        @DecimalMin("0.1") BigDecimal lengthInches,
        @DecimalMin("0.1") BigDecimal widthInches,
        @DecimalMin("0.1") BigDecimal heightInches) {
}
