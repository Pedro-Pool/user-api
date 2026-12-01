package com.user.security.token.refresh;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenRotationResultTest {

    @Test
    @DisplayName("Should create successful rotation result")
    void test_01() {
        IssuedRefreshToken issuedToken = new IssuedRefreshToken(
                "raw-refresh-token",
                Instant.parse("2026-12-04T12:00:00Z")
        );

        RefreshTokenRotationResult result =
                RefreshTokenRotationResult.success(issuedToken);

        assertSame(issuedToken, result.issuedToken());
        assertNull(result.errorCode());
        assertFalse(result.sessionRevocationRequired());
    }

    @Test
    @DisplayName("Should create failed rotation result")
    void test_02() {
        RefreshTokenRotationResult result =
                RefreshTokenRotationResult.failure(
                        RefreshTokenErrorCode.INVALID_TOKEN
                );

        assertNull(result.issuedToken());
        assertEquals(RefreshTokenErrorCode.INVALID_TOKEN, result.errorCode());
        assertFalse(result.sessionRevocationRequired());
    }

    @Test
    @DisplayName("Should identify successful result")
    void test_03() {
        RefreshTokenRotationResult result =
                RefreshTokenRotationResult.success(
                        new IssuedRefreshToken(
                                "raw-refresh-token",
                                Instant.parse("2026-12-04T12:00:00Z")
                        )
                );

        assertTrue(result.isSuccessful());
    }

    @Test
    @DisplayName("Should identify failed result")
    void test_04() {
        RefreshTokenRotationResult result =
                RefreshTokenRotationResult.failure(
                        RefreshTokenErrorCode.INVALID_TOKEN
                );

        assertFalse(result.isSuccessful());
    }

    @Test
    @DisplayName("Should reject result containing token and error")
    void test_05() {
        IssuedRefreshToken issuedToken = new IssuedRefreshToken(
                "raw-refresh-token",
                Instant.parse("2026-12-04T12:00:00Z")
        );

        assertThrows(IllegalArgumentException.class, () ->
                new RefreshTokenRotationResult(
                        issuedToken,
                        RefreshTokenErrorCode.INVALID_TOKEN,
                        false,
                        null
                )
        );
    }

    @Test
    @DisplayName("Should reject result without token and error")
    void test_06() {
        assertThrows(IllegalArgumentException.class, () ->
                new RefreshTokenRotationResult(null, null, false,null)
        );
    }

    @Test
    @DisplayName("Should require session revocation for reused token")
    void test_07() {
        UUID sessionId = UUID.randomUUID();

        RefreshTokenRotationResult result =
                RefreshTokenRotationResult.reused(sessionId);

        assertEquals(RefreshTokenErrorCode.REUSED_TOKEN, result.errorCode());
        assertTrue(result.sessionRevocationRequired());
        assertEquals(sessionId, result.sessionId());
        assertFalse(result.isSuccessful());
        assertNull(result.issuedToken());
    }

    @Test
    @DisplayName("Should reject reused token without session revocation")
    void test_08() {
        UUID sessionId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                new RefreshTokenRotationResult(
                        null,
                        RefreshTokenErrorCode.REUSED_TOKEN,
                        false,
                        sessionId
                )
        );
    }

    @Test
    @DisplayName("Should reject session revocation for other errors")
    void test_09() {
        UUID sessionId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                new RefreshTokenRotationResult(
                        null,
                        RefreshTokenErrorCode.INVALID_TOKEN,
                        true,
                        sessionId
                )
        );
    }

    @Test
    @DisplayName("Should reject null issued token")
    void test_10() {
        assertThrows(NullPointerException.class, () ->
                RefreshTokenRotationResult.success(null)
        );
    }

    @Test
    @DisplayName("Should reject null error code")
    void test_11() {
        assertThrows(NullPointerException.class, () ->
                RefreshTokenRotationResult.failure(null)
        );
    }
}