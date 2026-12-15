package com.example.minesweeper.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET =
            "unit-test-secret-0123456789-abcdefghijklmnop";

    @Test
    void issueAndParseRoundTrip() {
        JwtService jwt = new JwtService(SECRET);
        String token = jwt.issue(42L, "alice", "USER");

        TokenClaims claims = jwt.parse(token);

        assertEquals(42L, claims.userId());
        assertEquals("alice", claims.username());
        assertEquals("USER", claims.role());
        assertTrue(claims.expiresAt().isAfter(java.time.Instant.now()));
    }

    @Test
    void tokenFromAnotherSecretIsRejected() {
        JwtService issuer = new JwtService(SECRET);
        JwtService verifier = new JwtService(SECRET + "-other");

        String token = issuer.issue(1L, "bob", "USER");

        assertThrows(IllegalArgumentException.class, () -> verifier.parse(token));
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService jwt = new JwtService(SECRET, Duration.ofMillis(1));
        String token = jwt.issue(1L, "carol", "USER");

        assertThrows(IllegalArgumentException.class, () -> jwt.parse(token));
    }

    @Test
    void garbageTokenIsRejected() {
        JwtService jwt = new JwtService(SECRET);

        assertThrows(IllegalArgumentException.class, () -> jwt.parse("not-a-jwt"));
        assertThrows(IllegalArgumentException.class, () -> jwt.parse(""));
        assertThrows(IllegalArgumentException.class, () -> jwt.parse(null));
    }

    @Test
    void blankSecretIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService(" "));
    }
}
