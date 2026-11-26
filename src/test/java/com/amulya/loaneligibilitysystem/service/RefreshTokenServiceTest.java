package com.amulya.loaneligibilitysystem.service;

import com.amulya.loaneligibilitysystem.entity.RefreshToken;
import com.amulya.loaneligibilitysystem.entity.User;
import com.amulya.loaneligibilitysystem.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final long REFRESH_EXPIRATION_MS = 600_000L;   // 10 minutes

    @Mock private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks private RefreshTokenService service;

    private User user;

    @BeforeEach
    void setUp() {
        // @Value is filled in by Spring, which isn't running in a unit test, so we set the field by hand
        ReflectionTestUtils.setField(service, "refreshExpirationMs", REFRESH_EXPIRATION_MS);

        user = new User();
        user.setId(1L);
        user.setUsername("amulya");
    }

    private RefreshToken tokenExpiringAt(Instant expiry) {
        RefreshToken t = new RefreshToken();
        t.setUser(user);
        t.setToken("abc-123");
        t.setExpiryDate(expiry);
        return t;
    }

    // =====================================================================
    //  create()
    // =====================================================================

    @Test
    void createDeletesTheOldTokenBeforeSavingTheNewOne() {
        service.create(user);

        InOrder inOrder = inOrder(refreshTokenRepository);
        inOrder.verify(refreshTokenRepository).deleteByUser(user);                  // first
        inOrder.verify(refreshTokenRepository).save(any(RefreshToken.class));       // then
    }

    @Test
    void createBuildsAnUnexpiredTokenForTheUser() {
        Instant before = Instant.now();
        service.create(user);
        Instant after = Instant.now();

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken saved = captor.getValue();

        assertSame(user, saved.getUser());
        assertDoesNotThrow(() -> UUID.fromString(saved.getToken()));    // the value is a real UUID
        // expiry = (the moment of creation) + 10 minutes, so it lies between these two bounds
        assertFalse(saved.getExpiryDate().isBefore(before.plusMillis(REFRESH_EXPIRATION_MS)));
        assertFalse(saved.getExpiryDate().isAfter(after.plusMillis(REFRESH_EXPIRATION_MS)));
    }

    @Test
    void createReturnsWhatTheRepositorySaved() {
        RefreshToken fromDatabase = new RefreshToken();
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenReturn(fromDatabase);

        assertSame(fromDatabase, service.create(user));
    }

    // =====================================================================
    //  verify()
    // =====================================================================

    @Test
    void verifyRejectsAnUnknownToken() {
        when(refreshTokenRepository.findByToken("nope")).thenReturn(Optional.empty());

        BadCredentialsException ex = assertThrows(BadCredentialsException.class,
                () -> service.verify("nope"));

        assertEquals("Invalid refresh token", ex.getMessage());
    }

    @Test
    void verifyRejectsAnExpiredToken() {
        RefreshToken expired = tokenExpiringAt(Instant.now().minusSeconds(3600));   // expired an hour ago
        when(refreshTokenRepository.findByToken("abc-123")).thenReturn(Optional.of(expired));

        BadCredentialsException ex = assertThrows(BadCredentialsException.class,
                () -> service.verify("abc-123"));

        assertEquals("Refresh token expired, please log in again", ex.getMessage());
    }

    @Test
    void verifyReturnsAValidToken() {
        RefreshToken valid = tokenExpiringAt(Instant.now().plusSeconds(3600));      // valid for another hour
        when(refreshTokenRepository.findByToken("abc-123")).thenReturn(Optional.of(valid));
        //Yes, Optional.of(valid) is the simulated response returned by the mocked repository when service.verify("abc-123") calls it internally.
        //Here is the step-by-step flow of what happens during that test:

        assertSame(valid, service.verify("abc-123"));
    }

    // =====================================================================
    //  delete()
    // =====================================================================

    @Test
    void deleteRemovesAnExistingToken() {
        RefreshToken token = tokenExpiringAt(Instant.now().plusSeconds(3600));
        when(refreshTokenRepository.findByToken("abc-123")).thenReturn(Optional.of(token));

        service.delete("abc-123");

        verify(refreshTokenRepository).delete(token);
    }

    @Test
    void deleteDoesNothingWhenTheTokenDoesNotExist() {
        when(refreshTokenRepository.findByToken("nope")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> service.delete("nope"));      // logging out twice must not fail

        verify(refreshTokenRepository, never()).delete(any(RefreshToken.class));
    }
}