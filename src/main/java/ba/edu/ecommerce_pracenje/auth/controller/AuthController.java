package ba.edu.ecommerce_pracenje.auth.controller;

import ba.edu.ecommerce_pracenje.auth.dto.AuthUserResponse;
import ba.edu.ecommerce_pracenje.auth.dto.LoginRequest;
import ba.edu.ecommerce_pracenje.auth.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthUserResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest) {
        return authService.login(request, servletRequest);
    }

    @GetMapping("/me")
    public AuthUserResponse me(HttpServletRequest request) {
        return authService.currentUser(request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        authService.logout(request);
    }
}
