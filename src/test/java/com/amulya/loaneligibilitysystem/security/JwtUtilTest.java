package com.amulya.loaneligibilitysystem.security;

import com.amulya.loaneligibilitysystem.entity.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

// No Mockito here: JwtUtil depends on nothing, so we test the real class.
class JwtUtilTest {

    private static final String SECRET = "test-secret-key-for-unit-tests-only-1234567890";
    private static final String OTHER_SECRET = "a-completely-different-secret-key-0987654321";
    private static final long ONE_HOUR_MS = 3_600_000L;

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, ONE_HOUR_MS);

    // Reads a token with OUR OWN code, independent of JwtUtil, to see what is really inside it
    private Claims readClaims(String token) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    @Test
    void tokenContainsTheUsernameAndRole() {
        String token = jwtUtil.generateToken("amulya", Role.OFFICER);

        Claims claims = readClaims(token);

        assertEquals("amulya", claims.getSubject());
        assertEquals("OFFICER", claims.get("role", String.class));
    }

    @Test
    void extractUsernameReturnsTheSubject() {
        String token = jwtUtil.generateToken("amulya", Role.CUSTOMER);

        assertEquals("amulya", jwtUtil.extractUsername(token));
    }

    @Test
    void freshTokenIsValid() {
        String token = jwtUtil.generateToken("amulya", Role.CUSTOMER);

        assertTrue(jwtUtil.isValid(token));
    }

    @Test
    void tokenLivesForExactlyTheConfiguredTime() {
        Claims claims = readClaims(jwtUtil.generateToken("amulya", Role.CUSTOMER));

        long lifetimeMs = claims.getExpiration().getTime() - claims.getIssuedAt().getTime();

        assertEquals(ONE_HOUR_MS, lifetimeMs);
    }

    @Test
    void expiredTokenIsInvalid() {
        JwtUtil alreadyExpired = new JwtUtil(SECRET, -1000L);      // expires 1 second BEFORE it is issued
        String token = alreadyExpired.generateToken("amulya", Role.CUSTOMER);

        assertFalse(jwtUtil.isValid(token));
    }

    @Test
    void tokenSignedWithAnotherKeyIsInvalid() {
        JwtUtil attacker = new JwtUtil(OTHER_SECRET, ONE_HOUR_MS);
        String forged = attacker.generateToken("amulya", Role.OFFICER);

        assertFalse(jwtUtil.isValid(forged));
    }

    @ParameterizedTest
    @NullAndEmptySource                                  // runs with null and with ""
    @ValueSource(strings = {"garbage", "a.b.c"})         // and with these two
    void malformedTokensAreInvalid(String token) {
        assertFalse(jwtUtil.isValid(token));
    }

    @Test
    void extractUsernameFromAnInvalidTokenThrows() {
        assertThrows(JwtException.class, () -> jwtUtil.extractUsername("garbage"));
    }
}