
package ba.edu.ecommerce_pracenje.order.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class OrderResponse {

    private Long id;
    private Long customerId;
    private String customerName;
    private String status;
    private BigDecimal totalAmount;

    private String shippingName;
    private String shippingPhone;
    private String shippingStreet;
    private String shippingCity;
    private String shippingState;
    private String shippingPostalCode;
    private String shippingCountry;

    private BigDecimal weightOunces;
    private BigDecimal lengthInches;
    private BigDecimal widthInches;
    private BigDecimal heightInches;

    private LocalDateTime createdAt;

    private List<OrderItemResponse> items;

    public OrderResponse(
            Long id,
            Long customerId,
            String customerName,
            String status,
            BigDecimal totalAmount,
            String shippingName,
            String shippingPhone,
            String shippingStreet,
            String shippingCity,
            String shippingState,
            String shippingPostalCode,
            String shippingCountry,
            BigDecimal weightOunces,
            BigDecimal lengthInches,
            BigDecimal widthInches,
            BigDecimal heightInches,
            LocalDateTime createdAt,
            List<OrderItemResponse> items) {

        this.id = id;
        this.customerId = customerId;
        this.customerName = customerName;
        this.status = status;
        this.totalAmount = totalAmount;
        this.shippingName = shippingName;
        this.shippingPhone = shippingPhone;
        this.shippingStreet = shippingStreet;
        this.shippingCity = shippingCity;
        this.shippingState = shippingState;
        this.shippingPostalCode = shippingPostalCode;
        this.shippingCountry = shippingCountry;
        this.weightOunces = weightOunces;
        this.lengthInches = lengthInches;
        this.widthInches = widthInches;
        this.heightInches = heightInches;
        this.createdAt = createdAt;
        this.items = items;
    }

    public Long getId() {
        return id;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getStatus() {
        return status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getShippingName() {
        return shippingName;
    }

    public String getShippingPhone() {
        return shippingPhone;
    }

    public String getShippingStreet() {
        return shippingStreet;
    }

    public String getShippingCity() {
        return shippingCity;
    }

    public String getShippingState() {
        return shippingState;
    }

    public String getShippingPostalCode() {
        return shippingPostalCode;
    }

    public String getShippingCountry() {
        return shippingCountry;
    }

    public BigDecimal getWeightOunces() {
        return weightOunces;
    }

    public BigDecimal getLengthInches() {
        return lengthInches;
    }

    public BigDecimal getWidthInches() {
        return widthInches;
    }

    public BigDecimal getHeightInches() {
        return heightInches;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public List<OrderItemResponse> getItems() {
        return items;
    }
}
