package ba.edu.ecommerce_pracenje.dashboard.service;

import ba.edu.ecommerce_pracenje.dashboard.dto.DashboardStatsResponse;
import ba.edu.ecommerce_pracenje.order.repository.CustomerOrderRepository;
import ba.edu.ecommerce_pracenje.returns.repository.ReturnRequestRepository;
import ba.edu.ecommerce_pracenje.shipment.repository.ShipmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {
    private final CustomerOrderRepository orders;
    private final ShipmentRepository shipments;
    private final ReturnRequestRepository returns;

    public DashboardService(
            CustomerOrderRepository orders,
            ShipmentRepository shipments,
            ReturnRequestRepository returns) {
        this.orders = orders;
        this.shipments = shipments;
        this.returns = returns;
    }

    @Transactional(readOnly = true)
    public DashboardStatsResponse stats() {
        return new DashboardStatsResponse(
                orders.count(),
                orders.countPendingOrders(),
                shipments.countInTransitShipments(),
                shipments.countDeliveredShipments(),
                returns.countActiveRequests());
    }
}
