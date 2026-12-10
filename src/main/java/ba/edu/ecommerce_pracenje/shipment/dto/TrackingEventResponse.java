package ba.edu.ecommerce_pracenje.shipment.dto;
import ba.edu.ecommerce_pracenje.shipment.entity.TrackingEvent;
import java.time.LocalDateTime;
public record TrackingEventResponse(Long id,String status,String statusDetail,String message,LocalDateTime eventDate){public static TrackingEventResponse from(TrackingEvent e){return new TrackingEventResponse(e.getId(),e.getStatus(),e.getStatusDetail(),e.getMessage(),e.getEventDate());}}
