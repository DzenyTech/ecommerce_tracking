package ba.edu.ecommerce_pracenje.shipment.entity;

import ba.edu.ecommerce_pracenje.order.entity.CustomerOrder;
import jakarta.persistence.*;
import org.hibernate.annotations.NotFound;
import org.hibernate.annotations.NotFoundAction;
import java.time.LocalDateTime;

@Entity
@Table(name = "shipments")
public class Shipment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrder order;
    @Column(name = "easypost_shipment_id", unique = true, length = 100)
    private String easyPostShipmentId;
    @Column(name = "tracker_id", length = 100) private String trackerId;
    @Column(name = "tracking_code", length = 100) private String trackingCode;
    @Column(name = "tracking_url", length = 500) private String trackingUrl;
    @Column(name = "label_url", length = 500) private String labelUrl;
    @Column(length = 100) private String carrier;
    @Column(length = 100) private String service;
    @Column(name = "selected_rate_id", length = 100) private String selectedRateId;
    @Column(nullable = false, length = 50) private String status = "CREATED";
    @Column(name = "is_return", nullable = false) private boolean isReturn;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_shipment_id")
    @NotFound(action = NotFoundAction.IGNORE)
    private Shipment parentShipment;
    @Column(name = "created_at", insertable = false, updatable = false) private LocalDateTime createdAt;
    public Long getId(){return id;} public CustomerOrder getOrder(){return order;} public void setOrder(CustomerOrder v){order=v;}
    public String getEasyPostShipmentId(){return easyPostShipmentId;} public void setEasyPostShipmentId(String v){easyPostShipmentId=v;}
    public String getTrackerId(){return trackerId;} public void setTrackerId(String v){trackerId=v;}
    public String getTrackingCode(){return trackingCode;} public void setTrackingCode(String v){trackingCode=v;}
    public String getTrackingUrl(){return trackingUrl;} public void setTrackingUrl(String v){trackingUrl=v;}
    public String getLabelUrl(){return labelUrl;} public void setLabelUrl(String v){labelUrl=v;}
    public String getCarrier(){return carrier;} public void setCarrier(String v){carrier=v;}
    public String getService(){return service;} public void setService(String v){service=v;}
    public String getSelectedRateId(){return selectedRateId;} public void setSelectedRateId(String v){selectedRateId=v;}
    public String getStatus(){return status;} public void setStatus(String v){status=v;}
    public boolean isReturn(){return isReturn;} public void setReturn(boolean v){isReturn=v;}
    public Shipment getParentShipment(){return parentShipment;} public void setParentShipment(Shipment v){parentShipment=v;}
    public LocalDateTime getCreatedAt(){return createdAt;}
}
