package com.user.identity.entity;

import com.user.security.session.SessionRevocationReason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class UserSessionTest {

    private static final Instant NOW =
            Instant.parse("2026-11-23T12:00:00Z");

    private Clock clock;
    private User user;
    private UserSession session;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(NOW, ZoneOffset.UTC);
        user = mock(User.class);

        session = new UserSession(
                user,
                "Chrome Windows",
                "192.168.1.10",
                "Mozilla/5.0",
                NOW.plusSeconds(3600),
                clock
        );
    }

    @Test
    @DisplayName("Should create session with valid data")
    void test_01() {
        assertNotNull(session);
        assertEquals(user, session.getUser());
        assertEquals("Chrome Windows", session.getDeviceName());
        assertEquals("192.168.1.10", session.getIpAddress());
        assertEquals("Mozilla/5.0", session.getUserAgent());
        assertEquals(NOW.plusSeconds(3600), session.getExpiresAt());
        assertNull(session.getRevokedAt());
        assertNull(session.getRevocationReason());
    }

    @Test
    @DisplayName("Should generate refresh token family id")
    void test_02() {
        assertNotNull(session.getRefreshTokenFamilyId());
        assertDoesNotThrow(() ->
                UUID.fromString(session.getRefreshTokenFamilyId().toString())
        );
    }

    @Test
    @DisplayName("Should initialize timestamps onCreate")
    void test_03() {
        session.onCreate();

        assertEquals(NOW, session.getCreatedAt());
        assertEquals(NOW, session.getLastSeenAt());
    }

    @Test
    @DisplayName("Should reject null user")
    void test_04() {
        assertThrows(NullPointerException.class, () ->
                new UserSession(
                        null,
                        "Chrome Windows",
                        "192.168.1.10",
                        "Mozilla/5.0",
                        NOW.plusSeconds(3600),
                        clock
                )
        );
    }

    @Test
    @DisplayName("Should reject null expiration")
    void test_05() {
        assertThrows(NullPointerException.class, () ->
                new UserSession(
                        user,
                        "Chrome Windows",
                        "192.168.1.10",
                        "Mozilla/5.0",
                        null,
                        clock
                )
        );
    }

    @Test
    @DisplayName("Should reject expiration in the past or present")
    void test_06() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new UserSession(
                        user,
                        "Chrome Windows",
                        "192.168.1.10",
                        "Mozilla/5.0",
                        NOW,
                        clock
                )
        );
    }

    @Test
    @DisplayName("Should update last seen at")
    void test_07() {
        session.onCreate();

        Instant newLastSeenAt = NOW.plusSeconds(300);

        session.updateLastSeenAt(newLastSeenAt);

        assertEquals(newLastSeenAt, session.getLastSeenAt());
    }

    @Test
    @DisplayName("Should reject null last seen at")
    void test_08() {
        session.onCreate();

        assertThrows(NullPointerException.class,
                () -> session.updateLastSeenAt(null));
    }

    @Test
    @DisplayName("Should reject last seen at moving backwards")
    void test_09() {
        session.onCreate();

        assertThrows(IllegalArgumentException.class,
                () -> session.updateLastSeenAt(NOW.minusSeconds(1)));
    }

    @Test
    @DisplayName("Should reject last seen update after revocation")
    void test_10() {
        session.onCreate();

        session.revoke(
                SessionRevocationReason.USER_LOGOUT,
                NOW.plusSeconds(60)
        );

        assertThrows(IllegalStateException.class,
                () -> session.updateLastSeenAt(NOW.plusSeconds(120)));
    }

    @Test
    @DisplayName("Should revoke session with reason and timestamp")
    void test_11() {
        session.onCreate();

        Instant revokedAt = NOW.plusSeconds(60);

        session.revoke(
                SessionRevocationReason.USER_LOGOUT,
                revokedAt
        );

        assertEquals(revokedAt, session.getRevokedAt());
        assertEquals(
                SessionRevocationReason.USER_LOGOUT,
                session.getRevocationReason()
        );
    }

    @Test
    @DisplayName("Should not revoke session twice")
    void test_12() {
        session.onCreate();

        Instant firstRevocation = NOW.plusSeconds(60);

        session.revoke(
                SessionRevocationReason.USER_LOGOUT,
                firstRevocation
        );

        session.revoke(
                SessionRevocationReason.ADMIN_REVOCATION,
                NOW.plusSeconds(120)
        );

        assertEquals(firstRevocation, session.getRevokedAt());
        assertEquals(
                SessionRevocationReason.USER_LOGOUT,
                session.getRevocationReason()
        );
    }
}
