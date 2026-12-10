package ba.edu.ecommerce_pracenje.shipment.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity @Table(name="tracking_events")
public class TrackingEvent {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="shipment_id",nullable=false) private Shipment shipment;
    @Column(name="easypost_event_id",nullable=false,unique=true,length=100) private String easyPostEventId;
    @Column(nullable=false,length=50) private String status;
    @Column(name="status_detail",length=100) private String statusDetail;
    @Column(columnDefinition="text") private String message;
    @Column(name="event_date",nullable=false) private LocalDateTime eventDate;
    protected TrackingEvent() {}
    public TrackingEvent(Shipment s,String id,String status,String detail,String message,LocalDateTime date){this.shipment=s;this.easyPostEventId=id;this.status=status;this.statusDetail=detail;this.message=message;this.eventDate=date;}
    public Long getId(){return id;} public String getStatus(){return status;} public String getStatusDetail(){return statusDetail;} public String getMessage(){return message;} public LocalDateTime getEventDate(){return eventDate;}
}
