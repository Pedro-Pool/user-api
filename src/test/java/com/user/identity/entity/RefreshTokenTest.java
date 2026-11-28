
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
    @DisplayName("01 - Should create refresh token with valid data")
    void shouldCreateRefreshTokenWithValidData() {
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
    @DisplayName("02 - Should inherit token family ID from session")
    void shouldInheritTokenFamilyIdFromSession() {
        UserSession session = createSession();

        RefreshToken token = createRefreshToken(session);

        assertEquals(
                session.getRefreshTokenFamilyId(),
                token.getFamilyId()
        );
    }

    @Test
    @DisplayName("03 - Should reject null session")
    void shouldRejectNullSession() {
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
    @DisplayName("04 - Should reject null token hash")
    void shouldRejectNullTokenHash() {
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
    @DisplayName("05 - Should reject token hash with invalid length")
    void shouldRejectTokenHashWithInvalidLength() {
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
    @DisplayName("06 - Should reject expiration at or before issuance")
    void shouldRejectExpirationAtOrBeforeIssuance() {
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
    @DisplayName("07 - Should reject expiration after session expiration")
    void shouldRejectExpirationAfterSessionExpiration() {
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
    @DisplayName("08 - Should consume token and associate replacement")
    void shouldConsumeTokenAndAssociateReplacement() {
        UserSession session = createSession();

        RefreshToken original = createRefreshToken(session);
        RefreshToken replacement = createRefreshToken(session);

        Instant consumedAt = NOW.plusSeconds(60);

        original.consume(consumedAt, replacement);

        assertEquals(consumedAt, original.getConsumedAt());
        assertEquals(replacement, original.getReplacedBy());
    }

    @Test
    @DisplayName("09 - Should reject replacement from another session")
    void shouldRejectReplacementFromAnotherSession() {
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
    @DisplayName("10 - Should reject token replacing itself")
    void shouldRejectTokenReplacingItself() {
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
    @DisplayName("11 - Should prevent token from being consumed twice")
    void shouldPreventTokenFromBeingConsumedTwice() {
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
    @DisplayName("12 - Should reject consumption after expiration")
    void shouldRejectConsumptionAfterExpiration() {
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
    @DisplayName("13 - Should revoke token")
    void shouldRevokeToken() {
        RefreshToken token = createRefreshToken(createSession());

        token.revoke(NOW.plusSeconds(60));

        assertEquals(NOW.plusSeconds(60), token.getRevokedAt());
    }

    @Test
    @DisplayName("14 - Should reject revocation before issuance")
    void shouldRejectRevocationBeforeIssuance() {
        RefreshToken token = createRefreshToken(createSession());

        assertThrows(
                IllegalArgumentException.class,
                () -> token.revoke(NOW.minusSeconds(1))
        );
    }

    @Test
    @DisplayName("15 - Should determine token activity correctly")
    void shouldDetermineTokenActivityCorrectly() {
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
