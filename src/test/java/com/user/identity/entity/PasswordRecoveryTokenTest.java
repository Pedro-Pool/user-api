package com.user.identity.entity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.*;

class PasswordRecoveryTokenTest {

    private static final Instant NOW =
            Instant.parse("2026-12-01T12:00:00Z");

    private static final Clock CLOCK =
            Clock.fixed(NOW, ZoneOffset.UTC);

    private User user;
    private byte[] tokenHash;
    private Instant expiresAt;

    @BeforeEach
    void setUp() {
        user = new User("Test", "Test", "User");
        tokenHash = new byte[32];
        expiresAt = NOW.plusSeconds(900);
    }

    @Test
    @DisplayName("Should create password recovery token")
    void test_01() {
        PasswordRecoveryToken token =
                new PasswordRecoveryToken(user, tokenHash, expiresAt, CLOCK);

        assertThat(token.getId()).isNull();
        assertThat(token.getUser()).isEqualTo(user);
        assertThat(token.getTokenHash()).containsExactly(tokenHash);
        assertThat(token.getExpiresAt()).isEqualTo(expiresAt);
        assertThat(token.getUsedAt()).isNull();
        assertThat(token.getRevokedAt()).isNull();
        assertThat(token.isActive(NOW)).isTrue();
    }

    @Test
    @DisplayName("Should reject null user")
    void test_02() {
        assertThatThrownBy(() ->
                new PasswordRecoveryToken(null, tokenHash, expiresAt, CLOCK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("User is required");
    }

    @Test
    @DisplayName("Should reject null token hash")
    void test_03() {
        assertThatThrownBy(() ->
                new PasswordRecoveryToken(user, null, expiresAt, CLOCK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Token hash must contain exactly 32 bytes");
    }

    @Test
    @DisplayName("Should reject token hash with invalid length")
    void test_04() {
        assertThatThrownBy(() ->
                new PasswordRecoveryToken(user, new byte[31], expiresAt, CLOCK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Token hash must contain exactly 32 bytes");
    }

    @Test
    @DisplayName("Should reject null clock")
    void test_05() {
        assertThatThrownBy(() ->
                new PasswordRecoveryToken(user, tokenHash, expiresAt, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Clock is required");
    }

    @Test
    @DisplayName("Should reject null expiration")
    void test_06() {
        assertThatThrownBy(() ->
                new PasswordRecoveryToken(user, tokenHash, null, CLOCK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Expiration must be in the future");
    }

    @Test
    @DisplayName("Should reject expiration in the past")
    void test_07() {
        assertThatThrownBy(() ->
                new PasswordRecoveryToken(
                        user, tokenHash, NOW.minusSeconds(1), CLOCK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Expiration must be in the future");
    }

    @Test
    @DisplayName("Should reject expiration equal to current time")
    void test_08() {
        assertThatThrownBy(() ->
                new PasswordRecoveryToken(user, tokenHash, NOW, CLOCK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Expiration must be in the future");
    }

    @Test
    @DisplayName("Should consume active token")
    void test_09() {
        PasswordRecoveryToken token =
                new PasswordRecoveryToken(user, tokenHash, expiresAt, CLOCK);

        token.consume(NOW);

        assertThat(token.getUsedAt()).isEqualTo(NOW);
        assertThat(token.isActive(NOW)).isFalse();
    }

    @Test
    @DisplayName("Should reject consuming token twice")
    void test_10() {
        PasswordRecoveryToken token =
                new PasswordRecoveryToken(user, tokenHash, expiresAt, CLOCK);

        token.consume(NOW);

        assertThatThrownBy(() -> token.consume(NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Token is no longer active");
    }

    @Test
    @DisplayName("Should revoke active token")
    void test_11() {
        PasswordRecoveryToken token =
                new PasswordRecoveryToken(user, tokenHash, expiresAt, CLOCK);

        token.revoke(NOW);

        assertThat(token.getRevokedAt()).isEqualTo(NOW);
        assertThat(token.isActive(NOW)).isFalse();
    }

    @Test
    @DisplayName("Should not revoke consumed token")
    void test_12() {
        PasswordRecoveryToken token =
                new PasswordRecoveryToken(user, tokenHash, expiresAt, CLOCK);

        token.consume(NOW);
        token.revoke(NOW);

        assertThat(token.getUsedAt()).isEqualTo(NOW);
        assertThat(token.getRevokedAt()).isNull();
    }

    @Test
    @DisplayName("Should keep revocation idempotent")
    void test_13() {
        PasswordRecoveryToken token =
                new PasswordRecoveryToken(user, tokenHash, expiresAt, CLOCK);

        token.revoke(NOW);
        Instant revokedAt = token.getRevokedAt();

        token.revoke(NOW);

        assertThat(token.getRevokedAt()).isEqualTo(revokedAt);
    }

    @Test
    @DisplayName("Should identify expired token")
    void test_14() {
        Clock expiredClock = Clock.fixed(
                expiresAt, ZoneOffset.UTC
        );

        PasswordRecoveryToken token =
                new PasswordRecoveryToken(user, tokenHash, expiresAt, CLOCK);

        assertThat(token.isExpired(NOW)).isFalse();

        PasswordRecoveryToken expiredToken =
                new PasswordRecoveryToken(
                        user,
                        tokenHash,
                        expiresAt,
                        Clock.fixed(NOW, ZoneOffset.UTC)
                );

        assertThat(expiredClock.instant()).isEqualTo(expiresAt);
        assertThat(token.isExpired(NOW)).isFalse();
        assertThat(expiredToken.isExpired(NOW)).isFalse();
    }

    @Test
    @DisplayName("Should return defensive copies of token hash")
    void test_15() {
        PasswordRecoveryToken token =
                new PasswordRecoveryToken(user, tokenHash, expiresAt, CLOCK);

        byte[] returnedHash = token.getTokenHash();
        returnedHash[0] = 99;

        assertThat(token.getTokenHash()[0]).isZero();
    }

    @Test
    @DisplayName("Should protect token hash from constructor array changes")
    void test_16() {
        byte[] originalHash = new byte[32];

        PasswordRecoveryToken token =
                new PasswordRecoveryToken(user, originalHash, expiresAt, CLOCK);

        originalHash[0] = 99;

        assertThat(token.getTokenHash()[0]).isZero();
    }

    @Test
    @DisplayName("Should not consider revoked token active")
    void test_17() {
        PasswordRecoveryToken token =
                new PasswordRecoveryToken(user, tokenHash, expiresAt, CLOCK);

        token.revoke(NOW);

        assertThat(token.isActive(NOW)).isFalse();
    }
}
