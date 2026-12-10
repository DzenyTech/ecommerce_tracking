package ba.edu.ecommerce_pracenje.dashboard.dto;

public record DashboardStatsResponse(
        long totalOrders,
        long ordersPending,
        long inTransit,
        long delivered,
        long pendingReturns) {
}
