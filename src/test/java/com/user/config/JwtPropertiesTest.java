package com.user.config;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtPropertiesTest {

    private static Validator validator;

    @BeforeAll
    static void setUp() {
        validator = Validation
                .buildDefaultValidatorFactory()
                .getValidator();
    }

    @Test
    @DisplayName("Should accept valid JWT properties")
    void test_01() {
        JwtProperties properties = new JwtProperties(
                "user-api",
                List.of("user-api"),
                900,
                "jwt-test-key-1",
                "private.pem",
                "public.pem"
        );

        assertThat(validator.validate(properties)).isEmpty();
    }

    @Test
    @DisplayName("Should reject blank issuer")
    void test_02() {
        JwtProperties properties = new JwtProperties(
                " ",
                List.of("user-api"),
                900,
                "jwt-test-key-1",
                "private.pem",
                "public.pem"
        );

        assertThat(validator.validate(properties)).isNotEmpty();
    }

    @Test
    @DisplayName("Should reject empty audience")
    void test_03() {
        JwtProperties properties = new JwtProperties(
                "user-api",
                List.of(),
                900,
                "jwt-test-key-1",
                "private.pem",
                "public.pem"
        );

        assertThat(validator.validate(properties)).isNotEmpty();
    }

    @Test
    @DisplayName("Should reject non-positive access token expiration")
    void test_04() {
        JwtProperties properties = new JwtProperties(
                "user-api",
                List.of("user-api"),
                0,
                "jwt-test-key-1",
                "private.pem",
                "public.pem"
        );

        assertThat(validator.validate(properties)).isNotEmpty();
    }

    @Test
    @DisplayName("Should reject blank key ID")
    void test_05() {
        JwtProperties properties = new JwtProperties(
                "user-api",
                List.of("user-api"),
                900,
                " ",
                "private.pem",
                "public.pem"
        );

        assertThat(validator.validate(properties)).isNotEmpty();
    }

    @Test
    @DisplayName("Should reject blank private key path")
    void test_06() {
        JwtProperties properties = new JwtProperties(
                "user-api",
                List.of("user-api"),
                900,
                "jwt-test-key-1",
                " ",
                "public.pem"
        );

        assertThat(validator.validate(properties)).isNotEmpty();
    }

    @Test
    @DisplayName("Should reject blank public key path")
    void test_07() {
        JwtProperties properties = new JwtProperties(
                "user-api",
                List.of("user-api"),
                900,
                "jwt-test-key-1",
                "private.pem",
                " "
        );

        assertThat(validator.validate(properties)).isNotEmpty();
    }

    @Test
    @DisplayName("Should reject blank audience entries")
    void test_08() {
        JwtProperties properties = new JwtProperties(
                "user-api",
                List.of("user-api", " "),
                900,
                "jwt-test-key-1",
                "private.pem",
                "public.pem"
        );

        assertThat(validator.validate(properties)).isNotEmpty();
    }
}
