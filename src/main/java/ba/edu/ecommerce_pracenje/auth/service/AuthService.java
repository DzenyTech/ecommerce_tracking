package ba.edu.ecommerce_pracenje.auth.service;

import ba.edu.ecommerce_pracenje.auth.dto.AuthUserResponse;
import ba.edu.ecommerce_pracenje.auth.dto.LoginRequest;
import ba.edu.ecommerce_pracenje.auth.entity.UserAccount;
import ba.edu.ecommerce_pracenje.auth.entity.UserRole;
import ba.edu.ecommerce_pracenje.auth.repository.UserAccountRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    public static final String SESSION_PRINCIPAL_ATTRIBUTE = "authenticatedUser";

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserAccountRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public AuthUserResponse login(LoginRequest request, HttpServletRequest servletRequest) {
        UserAccount account = users.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(AuthService::invalidCredentials);
        if (!passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw invalidCredentials();
        }
        if (account.getRole() == UserRole.USER && account.getCustomer() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "This user account is not linked to a customer record.");
        }

        HttpSession existing = servletRequest.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
        servletRequest.getSession(true).setAttribute(
                SESSION_PRINCIPAL_ATTRIBUTE,
                new SessionPrincipal(
                        account.getId(),
                        account.getFullName(),
                        account.getEmail(),
                        account.getRole(),
                        account.getCustomer() == null ? null : account.getCustomer().getId()));
        return AuthUserResponse.from(account);
    }

    public AuthUserResponse currentUser(HttpServletRequest request) {
        SessionPrincipal principal = requireAuthenticated(request);
        return new AuthUserResponse(
                principal.id(),
                principal.fullName(),
                principal.email(),
                principal.role().name(),
                principal.customerId());
    }

    public SessionPrincipal requireAuthenticated(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object principal = session == null ? null : session.getAttribute(SESSION_PRINCIPAL_ATTRIBUTE);
        if (principal instanceof SessionPrincipal authenticated) {
            return authenticated;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in to continue.");
    }

    public SessionPrincipal requireRole(HttpServletRequest request, UserRole role) {
        SessionPrincipal principal = requireAuthenticated(request);
        if (principal.role() != role) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This action is not available for your role.");
        }
        return principal;
    }

    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    private static ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
    }
}
