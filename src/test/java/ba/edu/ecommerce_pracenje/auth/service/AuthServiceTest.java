package ba.edu.ecommerce_pracenje.auth.service;

import ba.edu.ecommerce_pracenje.auth.dto.LoginRequest;
import ba.edu.ecommerce_pracenje.auth.entity.UserAccount;
import ba.edu.ecommerce_pracenje.auth.entity.UserRole;
import ba.edu.ecommerce_pracenje.auth.repository.UserAccountRepository;
import ba.edu.ecommerce_pracenje.customer.entity.Customer;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    @Test
    void loginStoresRoleAndCustomerInSessionWithoutReturningPassword() {
        UserAccountRepository users = mock(UserAccountRepository.class);
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession session = mock(HttpSession.class);
        UserAccount account = mock(UserAccount.class);
        Customer customer = mock(Customer.class);
        var encoder = new BCryptPasswordEncoder();
        when(users.findByEmailIgnoreCase("korisnik@prodavnica.ba")).thenReturn(Optional.of(account));
        when(account.getPasswordHash()).thenReturn(encoder.encode("korisnik123"));
        when(account.getId()).thenReturn(12L);
        when(account.getFullName()).thenReturn("Korisnik prodavnice");
        when(account.getEmail()).thenReturn("korisnik@prodavnica.ba");
        when(account.getRole()).thenReturn(UserRole.USER);
        when(account.getCustomer()).thenReturn(customer);
        when(customer.getId()).thenReturn(1L);
        when(request.getSession(false)).thenReturn(null);
        when(request.getSession(true)).thenReturn(session);

        AuthService service = new AuthService(users, encoder);
        var response = service.login(
                new LoginRequest("korisnik@prodavnica.ba", "korisnik123"),
                request);

        assertEquals("USER", response.role());
        assertEquals(1L, response.customerId());
        verify(session).setAttribute(eq(AuthService.SESSION_PRINCIPAL_ATTRIBUTE), any(SessionPrincipal.class));
        verify(request).getSession(true);
    }

    @Test
    void loginRejectsIncorrectPasswordWithoutCreatingASession() {
        UserAccountRepository users = mock(UserAccountRepository.class);
        HttpServletRequest request = mock(HttpServletRequest.class);
        UserAccount account = mock(UserAccount.class);
        var encoder = new BCryptPasswordEncoder();
        when(users.findByEmailIgnoreCase("admin@prodavnica.ba")).thenReturn(Optional.of(account));
        when(account.getPasswordHash()).thenReturn(encoder.encode("admin123"));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> new AuthService(users, encoder).login(
                        new LoginRequest("admin@prodavnica.ba", "wrong-password"),
                        request));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(request, never()).getSession(true);
    }
}
