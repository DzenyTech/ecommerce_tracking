
package ba.edu.ecommerce_pracenje.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;
import java.util.List;

public class CreateOrderRequest {

    private Long customerId;

    @NotBlank(message = "Shipping name is required")
    private String shippingName;

    private String shippingPhone;

    @NotBlank(message = "Shipping street is required")
    private String shippingStreet;

    @NotBlank(message = "Shipping city is required")
    private String shippingCity;

    private String shippingState;

    @NotBlank(message = "Shipping postal code is required")
    private String shippingPostalCode;

    private String shippingCountry;

    @DecimalMin(value = "0.1", message = "Weight must be greater than zero")
    private BigDecimal weightOunces;

    @DecimalMin(value = "0.1", message = "Length must be greater than zero")
    private BigDecimal lengthInches;

    @DecimalMin(value = "0.1", message = "Width must be greater than zero")
    private BigDecimal widthInches;

    @DecimalMin(value = "0.1", message = "Height must be greater than zero")
    private BigDecimal heightInches;

    @NotEmpty(message = "Order must contain at least one product")
    @Valid
    private List<OrderItemRequest> items;

    public CreateOrderRequest() {
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public String getShippingName() {
        return shippingName;
    }

    public void setShippingName(String shippingName) {
        this.shippingName = shippingName;
    }

    public String getShippingPhone() {
        return shippingPhone;
    }

    public void setShippingPhone(String shippingPhone) {
        this.shippingPhone = shippingPhone;
    }

    public String getShippingStreet() {
        return shippingStreet;
    }

    public void setShippingStreet(String shippingStreet) {
        this.shippingStreet = shippingStreet;
    }

    public String getShippingCity() {
        return shippingCity;
    }

    public void setShippingCity(String shippingCity) {
        this.shippingCity = shippingCity;
    }

    public String getShippingState() {
        return shippingState;
    }

    public void setShippingState(String shippingState) {
        this.shippingState = shippingState;
    }

    public String getShippingPostalCode() {
        return shippingPostalCode;
    }

    public void setShippingPostalCode(String shippingPostalCode) {
        this.shippingPostalCode = shippingPostalCode;
    }

    public String getShippingCountry() {
        return shippingCountry;
    }

    public void setShippingCountry(String shippingCountry) {
        this.shippingCountry = shippingCountry;
    }

    public BigDecimal getWeightOunces() {
        return weightOunces;
    }

    public void setWeightOunces(BigDecimal weightOunces) {
        this.weightOunces = weightOunces;
    }

    public BigDecimal getLengthInches() {
        return lengthInches;
    }

    public void setLengthInches(BigDecimal lengthInches) {
        this.lengthInches = lengthInches;
    }

    public BigDecimal getWidthInches() {
        return widthInches;
    }

    public void setWidthInches(BigDecimal widthInches) {
        this.widthInches = widthInches;
    }

    public BigDecimal getHeightInches() {
        return heightInches;
    }

    public void setHeightInches(BigDecimal heightInches) {
        this.heightInches = heightInches;
    }

    public List<OrderItemRequest> getItems() {
        return items;
    }

    public void setItems(List<OrderItemRequest> items) {
        this.items = items;
    }
}
