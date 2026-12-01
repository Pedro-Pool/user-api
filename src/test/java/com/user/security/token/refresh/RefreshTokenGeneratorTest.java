package com.user.security.token.refresh;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenGeneratorTest {

    private final RefreshTokenGenerator generator =
            new RefreshTokenGenerator();

    @Test
    @DisplayName("Should generate non-null token")
    void test_01() {
        assertNotNull(generator.generate());
    }

    @Test
    @DisplayName("Should generate token with 43 characters")
    void test_02() {
        assertEquals(43, generator.generate().length());
    }

    @Test
    @DisplayName("Should generate URL-safe Base64 token")
    void test_03() {
        String token = generator.generate();

        assertTrue(token.matches("[A-Za-z0-9_-]{43}"));
    }

    @Test
    @DisplayName("Should generate different tokens")
    void test_04() {
        String first = generator.generate();
        String second = generator.generate();

        assertNotEquals(first, second);
    }

    @Test
    @DisplayName("Should generate token with 32 random bytes")
    void test_05() {
        String token = generator.generate();

        byte[] decoded = Base64.getUrlDecoder().decode(token);

        assertEquals(32, decoded.length);
    }

    @Test
    @DisplayName("Should generate SHA-256 hash with 32 bytes")
    void test_06() {
        byte[] hash = generator.hash(generator.generate());

        assertEquals(32, hash.length);
    }

    @Test
    @DisplayName("Should generate same hash for same token")
    void test_07() {
        String token = generator.generate();

        assertArrayEquals(
                generator.hash(token),
                generator.hash(token)
        );
    }

    @Test
    @DisplayName("Should generate different hashes for different tokens")
    void test_08() {
        String first = generator.generate();
        String second = generator.generate();

        assertFalse(
                java.util.Arrays.equals(
                        generator.hash(first),
                        generator.hash(second)
                )
        );
    }

    @Test
    @DisplayName("Should reject null token")
    void test_09() {
        assertThrows(
                IllegalArgumentException.class,
                () -> generator.hash(null)
        );
    }

    @Test
    @DisplayName("Should reject blank token")
    void test_10() {
        assertThrows(
                IllegalArgumentException.class,
                () -> generator.hash(" ")
        );
    }

    @Test
    @DisplayName("Should reject invalid token format")
    void test_11() {
        assertThrows(
                IllegalArgumentException.class,
                () -> generator.hash("invalid-token")
        );
    }
}
