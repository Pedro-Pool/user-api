package com.user.security.token.refresh;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenRotationExceptionTest {

    @Test
    @DisplayName("Should create exception with error code")
    void test_01() {
        RefreshTokenRotationException exception =
                new RefreshTokenRotationException(
                        RefreshTokenErrorCode.INVALID_TOKEN
                );

        assertEquals(
                RefreshTokenErrorCode.INVALID_TOKEN,
                exception.getErrorCode()
        );
    }

    @Test
    @DisplayName("Should use error code as exception message")
    void test_02() {
        RefreshTokenRotationException exception =
                new RefreshTokenRotationException(
                        RefreshTokenErrorCode.EXPIRED_TOKEN
                );

        assertEquals("EXPIRED_TOKEN", exception.getMessage());
    }

    @Test
    @DisplayName("Should reject null error code")
    void test_03() {
        assertThrows(
                NullPointerException.class,
                () -> new RefreshTokenRotationException(null)
        );
    }

    @Test
    @DisplayName("Should preserve original cause")
    void test_04() {
        RuntimeException cause = new RuntimeException("Database failure");

        RefreshTokenRotationException exception =
                new RefreshTokenRotationException(
                        RefreshTokenErrorCode.INVALID_TOKEN,
                        cause
                );

        assertSame(cause, exception.getCause());
    }

    @Test
    @DisplayName("Should reject null error code when cause is provided")
    void test_05() {
        assertThrows(
                NullPointerException.class,
                () -> new RefreshTokenRotationException(
                        null,
                        new RuntimeException()
                )
        );
    }
}