package ba.edu.ecommerce_pracenje.returns.entity;

import ba.edu.ecommerce_pracenje.order.entity.CustomerOrder;
import ba.edu.ecommerce_pracenje.customer.entity.Customer;
import ba.edu.ecommerce_pracenje.shipment.entity.Shipment;
import jakarta.persistence.*;
import org.hibernate.annotations.NotFound;
import org.hibernate.annotations.NotFoundAction;

import java.time.LocalDateTime;

@Entity
@Table(name = "return_requests")
public class ReturnRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrder order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shipment_id")
    @NotFound(action = NotFoundAction.IGNORE)
    private Shipment originalShipment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "return_shipment_id", unique = true)
    @NotFound(action = NotFoundAction.IGNORE)
    private Shipment returnShipment;

    @Column(nullable = false, columnDefinition = "text")
    private String reason;

    @Column(columnDefinition = "text")
    private String notes;

    @Column(nullable = false, length = 30)
    private String status = "REQUESTED";

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    protected ReturnRequest() {
    }

    public ReturnRequest(CustomerOrder order, String reason) {
        this(order, reason, null);
    }

    public ReturnRequest(CustomerOrder order, String reason, String notes) {
        this.order = order;
        this.reason = reason;
        this.notes = notes;
        this.requestedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public CustomerOrder getOrder() { return order; }
    public Shipment getOriginalShipment() { return originalShipment; }
    public void setOriginalShipment(Shipment originalShipment) { this.originalShipment = originalShipment; }
    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer customer) { this.customer = customer; }
    public Shipment getReturnShipment() { return returnShipment; }
    public void setReturnShipment(Shipment returnShipment) { this.returnShipment = returnShipment; }
    public String getReason() { return reason; }
    public String getNotes() { return notes; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(LocalDateTime deliveredAt) { this.deliveredAt = deliveredAt; }
    public LocalDateTime getProcessedAt() { return processedAt; }
    public void setProcessedAt(LocalDateTime processedAt) { this.processedAt = processedAt; }
}
