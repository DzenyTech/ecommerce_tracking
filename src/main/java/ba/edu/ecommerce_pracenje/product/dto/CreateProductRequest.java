
package ba.edu.ecommerce_pracenje.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class CreateProductRequest {

    @NotBlank(message = "Product name is required")
    @Size(max = 255, message = "Product name cannot exceed 255 characters")
    private String name;

    private String description;

    @NotNull(message = "Product price is required")
    @DecimalMin(value = "0.0", message = "Price cannot be negative")
    private BigDecimal price;

    @DecimalMin(value = "0.1", message = "Default weight must be greater than zero")
    private BigDecimal defaultWeightOunces;

    @DecimalMin(value = "0.1", message = "Default length must be greater than zero")
    private BigDecimal defaultLengthInches;

    @DecimalMin(value = "0.1", message = "Default width must be greater than zero")
    private BigDecimal defaultWidthInches;

    @DecimalMin(value = "0.1", message = "Default height must be greater than zero")
    private BigDecimal defaultHeightInches;

    private Boolean isActive = true;

    public CreateProductRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public BigDecimal getDefaultWeightOunces() {
        return defaultWeightOunces;
    }

    public void setDefaultWeightOunces(BigDecimal defaultWeightOunces) {
        this.defaultWeightOunces = defaultWeightOunces;
    }

    public BigDecimal getDefaultLengthInches() {
        return defaultLengthInches;
    }

    public void setDefaultLengthInches(BigDecimal defaultLengthInches) {
        this.defaultLengthInches = defaultLengthInches;
    }

    public BigDecimal getDefaultWidthInches() {
        return defaultWidthInches;
    }

    public void setDefaultWidthInches(BigDecimal defaultWidthInches) {
        this.defaultWidthInches = defaultWidthInches;
    }

    public BigDecimal getDefaultHeightInches() {
        return defaultHeightInches;
    }

    public void setDefaultHeightInches(BigDecimal defaultHeightInches) {
        this.defaultHeightInches = defaultHeightInches;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean active) {
        isActive = active;
    }
}
