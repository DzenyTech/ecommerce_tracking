package ba.edu.ecommerce_pracenje.shipment.dto;
import ba.edu.ecommerce_pracenje.shipment.entity.Shipment;
import java.time.LocalDateTime;
public record ShipmentResponse(Long id,Long orderId,String destinationCity,String easyPostShipmentId,String trackerId,String trackingCode,String trackingUrl,String labelUrl,String carrier,String service,String status,boolean isReturn,Long parentShipmentId,LocalDateTime createdAt) {
 public static ShipmentResponse from(Shipment s){return new ShipmentResponse(s.getId(),s.getOrder().getId(),s.getOrder().getShippingCity(),s.getEasyPostShipmentId(),s.getTrackerId(),s.getTrackingCode(),s.getTrackingUrl(),s.getLabelUrl(),s.getCarrier(),s.getService(),s.getStatus(),s.isReturn(),s.getParentShipment()==null?null:s.getParentShipment().getId(),s.getCreatedAt());}
}
