package com.user.identity.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenTest {

    private static final Instant NOW =
            Instant.parse("2026-11-26T12:00:00Z");

    private static final Clock CLOCK =
            Clock.fixed(NOW, ZoneOffset.UTC);

    private static final long SEVEN_DAYS = 7L * 24 * 60 * 60;

    private static final long THIRTY_DAYS = 30L * 24 * 60 * 60;

    private UserSession createSession() {
        User user = new User(
                "Pedro Silva",
                "Pedro",
                "Silva",
                CLOCK
        );

        return new UserSession(
                user,
                "Chrome Windows",
                "192.168.1.10",
                "Mozilla/5.0",
                NOW.plusSeconds(THIRTY_DAYS),
                CLOCK
        );
    }

    private RefreshToken createRefreshToken(UserSession session) {
        return new RefreshToken(
                session,
                new byte[32],
                NOW.plusSeconds(SEVEN_DAYS),
                CLOCK
        );
    }

    @Test
    @DisplayName("Should create refresh token with valid data")
    void test_01() {
        UserSession session = createSession();
        byte[] hash = new byte[32];

        RefreshToken token = new RefreshToken(
                session,
                hash,
                NOW.plusSeconds(SEVEN_DAYS),
                CLOCK
        );

        assertNotNull(token.getSession());
        assertEquals(session, token.getSession());
        assertArrayEquals(hash, token.getTokenHash());
        assertEquals(NOW, token.getIssuedAt());
        assertEquals(NOW.plusSeconds(SEVEN_DAYS), token.getExpiresAt());
        assertNull(token.getConsumedAt());
        assertNull(token.getRevokedAt());
        assertNull(token.getReplacedBy());
    }

    @Test
    @DisplayName("Should inherit token family ID from session")
    void test_02() {
        UserSession session = createSession();

        RefreshToken token = createRefreshToken(session);

        assertEquals(
                session.getRefreshTokenFamilyId(),
                token.getFamilyId()
        );
    }

    @Test
    @DisplayName("Should reject null session")
    void test_03() {
        assertThrows(
                NullPointerException.class,
                () -> new RefreshToken(
                        null,
                        new byte[32],
                        NOW.plusSeconds(SEVEN_DAYS),
                        CLOCK
                )
        );
    }

    @Test
    @DisplayName("Should reject null token hash")
    void test_04() {
        UserSession session = createSession();

        assertThrows(
                NullPointerException.class,
                () -> new RefreshToken(
                        session,
                        null,
                        NOW.plusSeconds(SEVEN_DAYS),
                        CLOCK
                )
        );
    }

    @Test
    @DisplayName("Should reject token hash with invalid length")
    void test_05() {
        UserSession session = createSession();

        assertThrows(
                IllegalArgumentException.class,
                () -> new RefreshToken(
                        session,
                        new byte[31],
                        NOW.plusSeconds(SEVEN_DAYS),
                        CLOCK
                )
        );
    }

    @Test
    @DisplayName("Should reject expiration at or before issuance")
    void test_06() {
        UserSession session = createSession();

        assertThrows(
                IllegalArgumentException.class,
                () -> new RefreshToken(
                        session,
                        new byte[32],
                        NOW,
                        CLOCK
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new RefreshToken(
                        session,
                        new byte[32],
                        NOW.minusSeconds(1),
                        CLOCK
                )
        );
    }

    @Test
    @DisplayName("Should reject expiration after session expiration")
    void test_07() {
        UserSession session = createSession();

        assertThrows(
                IllegalArgumentException.class,
                () -> new RefreshToken(
                        session,
                        new byte[32],
                        NOW.plusSeconds(THIRTY_DAYS + 1),
                        CLOCK
                )
        );
    }

    @Test
    @DisplayName("Should consume token and associate replacement")
    void test_08() {
        UserSession session = createSession();

        RefreshToken original = createRefreshToken(session);
        RefreshToken replacement = createRefreshToken(session);

        Instant consumedAt = NOW.plusSeconds(60);

        original.consume(consumedAt, replacement);

        assertEquals(consumedAt, original.getConsumedAt());
        assertEquals(replacement, original.getReplacedBy());
    }

    @Test
    @DisplayName("Should reject replacement from another session")
    void test_09() {
        RefreshToken original = createRefreshToken(createSession());

        RefreshToken replacement = createRefreshToken(createSession());

        assertThrows(
                IllegalArgumentException.class,
                () -> original.consume(
                        NOW.plusSeconds(60),
                        replacement
                )
        );
    }

    @Test
    @DisplayName("Should reject token replacing itself")
    void test_10() {
        RefreshToken token = createRefreshToken(createSession());

        assertThrows(
                IllegalArgumentException.class,
                () -> token.consume(
                        NOW.plusSeconds(60),
                        token
                )
        );
    }

    @Test
    @DisplayName("Should prevent token from being consumed twice")
    void test_11() {
        UserSession session = createSession();

        RefreshToken original = createRefreshToken(session);
        RefreshToken firstReplacement = createRefreshToken(session);
        RefreshToken secondReplacement = createRefreshToken(session);

        original.consume(
                NOW.plusSeconds(60),
                firstReplacement
        );

        assertThrows(
                IllegalStateException.class,
                () -> original.consume(
                        NOW.plusSeconds(120),
                        secondReplacement
                )
        );
    }

    @Test
    @DisplayName("Should reject consumption after expiration")
    void test_12() {
        UserSession session = createSession();

        RefreshToken token = new RefreshToken(
                session,
                new byte[32],
                NOW.plusSeconds(60),
                CLOCK
        );

        RefreshToken replacement = createRefreshToken(session);

        assertThrows(
                IllegalStateException.class,
                () -> token.consume(
                        NOW.plusSeconds(60),
                        replacement
                )
        );
    }

    @Test
    @DisplayName("Should revoke token")
    void test_13() {
        RefreshToken token = createRefreshToken(createSession());

        token.revoke(NOW.plusSeconds(60));

        assertEquals(NOW.plusSeconds(60), token.getRevokedAt());
    }

    @Test
    @DisplayName("Should reject revocation before issuance")
    void test_14() {
        RefreshToken token = createRefreshToken(createSession());

        assertThrows(
                IllegalArgumentException.class,
                () -> token.revoke(NOW.minusSeconds(1))
        );
    }

    @Test
    @DisplayName("Should determine token activity correctly")
    void test_15() {
        UserSession session = createSession();

        RefreshToken activeToken = createRefreshToken(session);

        RefreshToken expiredToken = new RefreshToken(
                session,
                new byte[32],
                NOW.plusSeconds(60),
                CLOCK
        );

        RefreshToken revokedToken = createRefreshToken(session);
        revokedToken.revoke(NOW.plusSeconds(30));

        RefreshToken consumedToken = createRefreshToken(session);
        RefreshToken replacement = createRefreshToken(session);

        consumedToken.consume(
                NOW.plusSeconds(30),
                replacement
        );

        assertTrue(activeToken.isActiveAt(NOW));

        assertFalse(
                expiredToken.isActiveAt(NOW.plusSeconds(60))
        );

        assertFalse(revokedToken.isActiveAt(NOW));

        assertFalse(consumedToken.isActiveAt(NOW));
    }
}
