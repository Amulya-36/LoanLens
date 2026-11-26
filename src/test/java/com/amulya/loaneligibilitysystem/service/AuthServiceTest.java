package com.amulya.loaneligibilitysystem.service;

import com.amulya.loaneligibilitysystem.dto.request.LoginRequest;
import com.amulya.loaneligibilitysystem.dto.request.RefreshRequest;
import com.amulya.loaneligibilitysystem.dto.request.RegisterRequest;
import com.amulya.loaneligibilitysystem.dto.response.AuthResponse;
import com.amulya.loaneligibilitysystem.dto.response.RegisterResponse;
import com.amulya.loaneligibilitysystem.entity.RefreshToken;
import com.amulya.loaneligibilitysystem.entity.Role;
import com.amulya.loaneligibilitysystem.entity.User;
import com.amulya.loaneligibilitysystem.exception.BadRequestException;
import com.amulya.loaneligibilitysystem.repository.UserRepository;
import com.amulya.loaneligibilitysystem.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtUtil jwtUtil;
    @Mock private RefreshTokenService refreshTokenService;

    @InjectMocks private AuthService service;

    // ---------- Helpers ----------

    // A user as it would be stored: the password is already a hash ("ENCODED")
    private User user(Role role) {
        User u = new User();
        u.setId(1L);
        u.setUsername("amulya");
        u.setEmail("amulya@example.com");
        u.setPassword("ENCODED");
        u.setRole(role);
        return u;
    }

    private RefreshToken refreshToken(User owner, String value) {
        RefreshToken t = new RefreshToken();
        t.setUser(owner);
        t.setToken(value);
        return t;
    }

    private RegisterRequest registerRequest() {
        return new RegisterRequest("amulya", "amulya@example.com", "password123");
    }

    // =====================================================================
    //  register()
    // =====================================================================

    @Test
    void registerRejectsTakenUsername() {
        when(userRepository.existsByUsername("amulya")).thenReturn(true);

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.register(registerRequest()));

        assertEquals("Username already taken", ex.getMessage());
        verify(userRepository, never()).existsByEmail(anyString());   // stopped at the first check
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerRejectsTakenEmail() {
        when(userRepository.existsByUsername("amulya")).thenReturn(false);
        when(userRepository.existsByEmail("amulya@example.com")).thenReturn(true);

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.register(registerRequest()));

        assertEquals("Email already registered", ex.getMessage());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerSavesCustomerWithEncodedPassword() {
        when(userRepository.existsByUsername("amulya")).thenReturn(false);
        when(userRepository.existsByEmail("amulya@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("ENCODED");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(1L);                         // the real database would assign the id
            return u;
        });

        RegisterResponse response = service.register(registerRequest());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("amulya", saved.getUsername());
        assertEquals("amulya@example.com", saved.getEmail());
        assertEquals("ENCODED", saved.getPassword());
        assertNotEquals("password123", saved.getPassword());   // never stored as plain text
        assertEquals(Role.CUSTOMER, saved.getRole());           // new users are always CUSTOMER

        assertEquals(new RegisterResponse(1L, "amulya", "amulya@example.com", Role.CUSTOMER),
                response);
    }

    // =====================================================================
    //  login()
    // =====================================================================

    @Test
    void loginRejectsUnknownUsername() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        BadCredentialsException ex = assertThrows(BadCredentialsException.class,
                () -> service.login(new LoginRequest("ghost", "password123")));

        assertEquals("Invalid username or password", ex.getMessage());
        verifyNoInteractions(passwordEncoder, jwtUtil, refreshTokenService);
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = user(Role.CUSTOMER);
        when(userRepository.findByUsername("amulya")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "ENCODED")).thenReturn(false);

        BadCredentialsException ex = assertThrows(BadCredentialsException.class,
                () -> service.login(new LoginRequest("amulya", "wrong-password")));

        // same message as for an unknown user, so attackers can't tell which part was wrong
        assertEquals("Invalid username or password", ex.getMessage());
        verifyNoInteractions(jwtUtil, refreshTokenService);
    }

    @ParameterizedTest
    @EnumSource(Role.class)                      // runs once for CUSTOMER and once for OFFICER
    void loginReturnsTokensForValidCredentials(Role role) {
        User user = user(role);
        when(userRepository.findByUsername("amulya")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "ENCODED")).thenReturn(true);
        when(jwtUtil.generateToken("amulya", role)).thenReturn("access-jwt");
        when(refreshTokenService.create(user)).thenReturn(refreshToken(user, "refresh-uuid"));

        AuthResponse response = service.login(new LoginRequest("amulya", "password123"));

        assertEquals(new AuthResponse("access-jwt", "refresh-uuid", "Bearer", "amulya", role),
                response);
    }

    // =====================================================================
    //  refresh()
    // =====================================================================

    @Test
    void refreshIssuesNewAccessAndRefreshTokens() {
        User user = user(Role.CUSTOMER);
        when(refreshTokenService.verify("old-refresh"))
                .thenReturn(refreshToken(user, "old-refresh"));
        when(jwtUtil.generateToken("amulya", Role.CUSTOMER)).thenReturn("new-access");
        when(refreshTokenService.create(user)).thenReturn(refreshToken(user, "new-refresh"));

        AuthResponse response = service.refresh(new RefreshRequest("old-refresh"));

        assertEquals(new AuthResponse("new-access", "new-refresh", "Bearer", "amulya", Role.CUSTOMER),
                response);
        verify(refreshTokenService).create(user);     // a NEW refresh token was created (rotation)
    }

    @Test
    void refreshFailsWhenTokenIsInvalid() {
        when(refreshTokenService.verify("bad-token"))
                .thenThrow(new BadCredentialsException("Invalid refresh token"));

        assertThrows(BadCredentialsException.class,
                () -> service.refresh(new RefreshRequest("bad-token")));

        verifyNoInteractions(jwtUtil);                 // no access token for an invalid refresh token
        verify(refreshTokenService, never()).create(any(User.class));
    }

    // =====================================================================
    //  logout()
    // =====================================================================

    @Test
    void logoutDeletesTheRefreshToken() {
        service.logout("some-refresh-token");

        verify(refreshTokenService).delete("some-refresh-token");
    }
}