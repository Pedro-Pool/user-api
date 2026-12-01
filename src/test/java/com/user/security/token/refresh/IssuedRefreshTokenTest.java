package com.user.security.token.refresh;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class IssuedRefreshTokenTest {

    private static final String RAW_TOKEN = "sensitive-refresh-token";

    private static final Instant EXPIRES_AT =
            Instant.parse("2026-12-03T12:00:00Z");

    @Test
    @DisplayName("Should create issued refresh token with valid data")
    void test_01() {
        IssuedRefreshToken result = new IssuedRefreshToken(
                RAW_TOKEN,
                EXPIRES_AT
        );

        assertNotNull(result);
        assertEquals(RAW_TOKEN, result.rawToken());
        assertEquals(EXPIRES_AT, result.expiresAt());
    }

    @Test
    @DisplayName("Should reject null raw token")
    void test_02() {
        assertThrows(
                NullPointerException.class,
                () -> new IssuedRefreshToken(null, EXPIRES_AT)
        );
    }

    @Test
    @DisplayName("Should reject null expiration")
    void test_03() {
        assertThrows(
                NullPointerException.class,
                () -> new IssuedRefreshToken(RAW_TOKEN, null)
        );
    }

    @Test
    @DisplayName("Should redact raw token from toString")
    void test_04() {
        IssuedRefreshToken result = new IssuedRefreshToken(
                RAW_TOKEN,
                EXPIRES_AT
        );

        String representation = result.toString();

        assertFalse(representation.contains(RAW_TOKEN));
        assertTrue(representation.contains("[REDACTED]"));
    }

    @Test
    @DisplayName("Should include expiration in toString")
    void test_05() {
        IssuedRefreshToken result = new IssuedRefreshToken(
                RAW_TOKEN,
                EXPIRES_AT
        );

        assertTrue(result.toString().contains(EXPIRES_AT.toString()));
    }
}