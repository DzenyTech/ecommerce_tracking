package ba.edu.ecommerce_pracenje.returns.dto;

import ba.edu.ecommerce_pracenje.returns.entity.ReturnRequest;
import java.time.LocalDateTime;

public record ReturnRequestResponse(
        Long id,
        Long orderId,
        Long originalShipmentId,
        Long customerId,
        String customerName,
        String reason,
        String notes,
        String status,
        LocalDateTime deliveredAt,
        Long returnShipmentId,
        String trackingCode,
        String trackingUrl,
        String labelUrl,
        String carrier,
        String shipmentStatus,
        LocalDateTime requestedAt,
        LocalDateTime processedAt) {

    public static ReturnRequestResponse from(ReturnRequest request) {
        var shipment = request.getReturnShipment();
        var originalShipment = request.getOriginalShipment() != null
                ? request.getOriginalShipment()
                : shipment == null ? null : shipment.getParentShipment();
        return new ReturnRequestResponse(
                request.getId(),
                request.getOrder().getId(),
                originalShipment == null ? null : originalShipment.getId(),
                request.getCustomer() == null ? null : request.getCustomer().getId(),
                request.getCustomer() == null
                        ? null
                        : request.getCustomer().getFirstName() + " " + request.getCustomer().getLastName(),
                request.getReason(),
                request.getNotes(),
                request.getStatus(),
                request.getDeliveredAt(),
                shipment == null ? null : shipment.getId(),
                shipment == null ? null : shipment.getTrackingCode(),
                shipment == null ? null : shipment.getTrackingUrl(),
                shipment == null ? null : shipment.getLabelUrl(),
                shipment == null ? null : shipment.getCarrier(),
                shipment == null ? null : shipment.getStatus(),
                request.getRequestedAt(),
                request.getProcessedAt());
    }
}
