package ba.edu.ecommerce_pracenje.returns.service;

import ba.edu.ecommerce_pracenje.common.exception.ResourceNotFoundException;
import ba.edu.ecommerce_pracenje.order.entity.CustomerOrder;
import ba.edu.ecommerce_pracenje.order.repository.CustomerOrderRepository;
import ba.edu.ecommerce_pracenje.notification.service.AdminNotificationService;
import ba.edu.ecommerce_pracenje.returns.dto.CreateReturnRequest;
import ba.edu.ecommerce_pracenje.returns.dto.ReturnRequestResponse;
import ba.edu.ecommerce_pracenje.returns.entity.ReturnRequest;
import ba.edu.ecommerce_pracenje.returns.repository.ReturnRequestRepository;
import ba.edu.ecommerce_pracenje.shipment.dto.ShipmentResponse;
import ba.edu.ecommerce_pracenje.shipment.entity.Shipment;
import ba.edu.ecommerce_pracenje.shipment.repository.ShipmentRepository;
import ba.edu.ecommerce_pracenje.shipment.repository.TrackingEventRepository;
import ba.edu.ecommerce_pracenje.shipment.service.ShipmentService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class ReturnRequestService {
    private final ReturnRequestRepository returnRequests;
    private final CustomerOrderRepository orders;
    private final ShipmentRepository shipments;
    private final ShipmentService shipmentService;
    private final TrackingEventRepository trackingEvents;
    private final AdminNotificationService notifications;

    public ReturnRequestService(
            ReturnRequestRepository returnRequests,
            CustomerOrderRepository orders,
            ShipmentRepository shipments,
            ShipmentService shipmentService,
            TrackingEventRepository trackingEvents,
            AdminNotificationService notifications) {
        this.returnRequests = returnRequests;
        this.orders = orders;
        this.shipments = shipments;
        this.shipmentService = shipmentService;
        this.trackingEvents = trackingEvents;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<ReturnRequestResponse> all() {
        return returnRequests.findAllByOrderByRequestedAtDesc().stream()
                .map(ReturnRequestResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReturnRequestResponse> allForCustomer(Long customerId) {
        return returnRequests.findByCustomer_IdOrderByRequestedAtDesc(customerId).stream()
                .map(ReturnRequestResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ReturnRequestResponse get(Long id) {
        return ReturnRequestResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public ReturnRequestResponse getForCustomer(Long id, Long customerId) {
        ReturnRequest request = find(id);
        if (request.getCustomer() == null || !request.getCustomer().getId().equals(customerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only view your own return requests.");
        }
        return ReturnRequestResponse.from(request);
    }

    @Transactional(readOnly = true)
    public List<ShipmentResponse> originalShipments() {
        return shipmentService.returnableOriginalShipments();
    }

    @Transactional(readOnly = true)
    public List<ShipmentResponse> originalShipments(Long customerId) {
        return shipmentService.returnableOriginalShipments(customerId);
    }

    @Transactional
    public ReturnRequestResponse create(CreateReturnRequest request) {
        return create(request, null);
    }

    @Transactional
    public ReturnRequestResponse create(CreateReturnRequest request, Long customerId) {
        CustomerOrder order = orders.findById(request.orderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + request.orderId()));
        if (customerId != null && !order.getCustomer().getId().equals(customerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only request a return for your own order.");
        }
        List<Shipment> originalShipments = shipments.findByOrder_IdAndIsReturnFalse(order.getId());
        if (originalShipments.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A return can only be requested after the order has a shipment.");
        }
        Shipment originalShipment = originalShipments.stream()
                .filter(shipment -> "delivered".equalsIgnoreCase(shipment.getStatus()))
                .max(Comparator.comparing(shipment ->
                        deliveryEventDate(shipment).orElse(LocalDateTime.MIN)))
                .orElseGet(() -> originalShipments.stream()
                        .max(Comparator.comparing(Shipment::getId))
                        .orElseThrow());
        LocalDateTime deliveredAt = null;
        if ("delivered".equalsIgnoreCase(originalShipment.getStatus())) {
            deliveredAt = requireRecentDelivery(originalShipment);
        }

        boolean requestAlreadyExists = returnRequests.findByOrder_IdOrderByRequestedAtDesc(order.getId())
                .stream()
                .anyMatch(existing -> !"REJECTED".equals(existing.getStatus()));
        if (requestAlreadyExists) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This order already has a return request.");
        }

        ReturnRequest saved = new ReturnRequest(
                order,
                request.reason().trim(),
                request.notes() == null || request.notes().isBlank() ? null : request.notes().trim());
        saved.setCustomer(order.getCustomer());
        saved.setOriginalShipment(originalShipment);
        saved.setDeliveredAt(deliveredAt);
        order.setStatus("RETURN_REQUESTED");
        orders.save(order);
        saved = returnRequests.save(saved);
        notifications.create(
                "Return requested",
                "Customer " + order.getCustomer().getFirstName() + " "
                        + order.getCustomer().getLastName() + " requested a return for order #"
                        + order.getId() + ". Reason: " + saved.getReason(),
                "RETURN",
                order.getId());
        return ReturnRequestResponse.from(saved);
    }

    @Transactional
    public ReturnRequestResponse approveAndCreateReturnShipment(Long id) {
        ReturnRequest returnRequest = findForUpdate(id);
        if (!"REQUESTED".equals(returnRequest.getStatus())
                && !"PENDING".equals(returnRequest.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only pending return requests can be approved for a return label.");
        }

        Shipment originalShipment = returnRequest.getOriginalShipment();
        if (originalShipment == null) {
            originalShipment = shipments.findByOrder_IdAndIsReturnFalse(returnRequest.getOrder().getId())
                    .stream()
                    .filter(shipment -> "delivered".equalsIgnoreCase(shipment.getStatus()))
                    .max(Comparator.comparing(shipment ->
                            deliveryEventDate(shipment).orElse(LocalDateTime.MIN)))
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "The original order shipment is no longer eligible for return."));
        }

        ShipmentResponse createdShipment = shipmentService.createReturnShipment(originalShipment);
        Shipment returnShipment = shipments.findById(createdShipment.id())
                .orElseThrow(() -> new IllegalStateException("Created return shipment was not persisted."));

        returnRequest.setReturnShipment(returnShipment);
        returnRequest.setStatus("APPROVED");
        returnRequest.setProcessedAt(LocalDateTime.now());
        return ReturnRequestResponse.from(returnRequests.save(returnRequest));
    }

    @Transactional
    public ReturnRequestResponse reject(Long id) {
        ReturnRequest returnRequest = findForUpdate(id);
        if (!"REQUESTED".equals(returnRequest.getStatus()) && !"PENDING".equals(returnRequest.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only pending return requests can be rejected.");
        }
        returnRequest.setStatus("REJECTED");
        returnRequest.setProcessedAt(LocalDateTime.now());
        if (returnRequest.getOriginalShipment() != null) {
            returnRequest.getOrder().setStatus(returnRequest.getOriginalShipment().getStatus().toUpperCase());
        }
        orders.save(returnRequest.getOrder());
        return ReturnRequestResponse.from(returnRequests.save(returnRequest));
    }

    private ReturnRequest find(Long id) {
        return returnRequests.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Return request not found: " + id));
    }

    private ReturnRequest findForUpdate(Long id) {
        return returnRequests.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Return request not found: " + id));
    }

    private LocalDateTime requireRecentDelivery(Shipment shipment) {
        LocalDateTime deliveredAt = deliveryEventDate(shipment)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "The shipment has no recorded delivery date, so the 14-day return period cannot be verified."));
        if (LocalDateTime.now().isAfter(deliveredAt.plusDays(14))) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The 14-day return period has expired for this shipment.");
        }
        return deliveredAt;
    }

    private Optional<LocalDateTime> deliveryEventDate(Shipment shipment) {
        return trackingEvents.findByShipment_IdOrderByEventDateAsc(shipment.getId()).stream()
                .filter(event -> "delivered".equalsIgnoreCase(event.getStatus()))
                .map(event -> event.getEventDate())
                .max(LocalDateTime::compareTo);
    }
}
