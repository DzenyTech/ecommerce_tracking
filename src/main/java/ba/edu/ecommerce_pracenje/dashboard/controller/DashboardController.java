package ba.edu.ecommerce_pracenje.dashboard.controller;

import ba.edu.ecommerce_pracenje.auth.entity.UserRole;
import ba.edu.ecommerce_pracenje.auth.service.AuthService;
import ba.edu.ecommerce_pracenje.dashboard.dto.DashboardStatsResponse;
import ba.edu.ecommerce_pracenje.dashboard.service.DashboardService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final DashboardService dashboard;
    private final AuthService auth;

    public DashboardController(DashboardService dashboard, AuthService auth) {
        this.dashboard = dashboard;
        this.auth = auth;
    }

    @GetMapping("/stats")
    public DashboardStatsResponse stats(HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);
        return dashboard.stats();
    }
}
