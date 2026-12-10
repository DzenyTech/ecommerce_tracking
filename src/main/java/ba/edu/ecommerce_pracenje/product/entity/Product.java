
package ba.edu.ecommerce_pracenje.product.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "default_weight_oz", precision = 10, scale = 2)
    private BigDecimal defaultWeightOunces;

    @Column(name = "default_length_in", precision = 10, scale = 2)
    private BigDecimal defaultLengthInches;

    @Column(name = "default_width_in", precision = 10, scale = 2)
    private BigDecimal defaultWidthInches;

    @Column(name = "default_height_in", precision = 10, scale = 2)
    private BigDecimal defaultHeightInches;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Product() {
    }

    public Long getId() {
        return id;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
