package ba.edu.ecommerce_pracenje.dashboard.service;

import ba.edu.ecommerce_pracenje.order.repository.CustomerOrderRepository;
import ba.edu.ecommerce_pracenje.returns.repository.ReturnRequestRepository;
import ba.edu.ecommerce_pracenje.shipment.repository.ShipmentRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DashboardServiceTest {
    @Test
    void returnsLiveCountsFromRepositories() {
        CustomerOrderRepository orders = mock(CustomerOrderRepository.class);
        ShipmentRepository shipments = mock(ShipmentRepository.class);
        ReturnRequestRepository returns = mock(ReturnRequestRepository.class);
        when(orders.count()).thenReturn(9L);
        when(orders.countPendingOrders()).thenReturn(3L);
        when(shipments.countInTransitShipments()).thenReturn(2L);
        when(shipments.countDeliveredShipments()).thenReturn(4L);
        when(returns.countActiveRequests()).thenReturn(1L);

        var result = new DashboardService(orders, shipments, returns).stats();

        assertEquals(9L, result.totalOrders());
        assertEquals(3L, result.ordersPending());
        assertEquals(2L, result.inTransit());
        assertEquals(4L, result.delivered());
        assertEquals(1L, result.pendingReturns());
    }
}
