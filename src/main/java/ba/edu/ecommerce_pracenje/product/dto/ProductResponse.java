
package ba.edu.ecommerce_pracenje.product.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ProductResponse {

    private Long id;
    private String name;
    private String description;
    private BigDecimal price;
    private BigDecimal defaultWeightOunces;
    private BigDecimal defaultLengthInches;
    private BigDecimal defaultWidthInches;
    private BigDecimal defaultHeightInches;
    private Boolean isActive;
    private LocalDateTime createdAt;

    public ProductResponse() {
    }

    public ProductResponse(
            Long id,
            String name,
            String description,
            BigDecimal price,
            BigDecimal defaultWeightOunces,
            BigDecimal defaultLengthInches,
            BigDecimal defaultWidthInches,
            BigDecimal defaultHeightInches,
            Boolean isActive,
            LocalDateTime createdAt) {

        this.id = id;
        this.name = name;
        this.description = description;
        this.price = price;
        this.defaultWeightOunces = defaultWeightOunces;
        this.defaultLengthInches = defaultLengthInches;
        this.defaultWidthInches = defaultWidthInches;
        this.defaultHeightInches = defaultHeightInches;
        this.isActive = isActive;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getDefaultWeightOunces() {
        return defaultWeightOunces;
    }

    public BigDecimal getDefaultLengthInches() {
        return defaultLengthInches;
    }

    public BigDecimal getDefaultWidthInches() {
        return defaultWidthInches;
    }

    public BigDecimal getDefaultHeightInches() {
        return defaultHeightInches;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
