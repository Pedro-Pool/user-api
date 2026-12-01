
package com.user.identity.repository;

import com.user.AbstractPostgresTest;
import com.user.identity.entity.User;
import com.user.identity.entity.UserSession;
import com.user.security.session.SessionRevocationReason;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class UserSessionRepositoryTest extends AbstractPostgresTest {

    private static final Instant NOW =
            Instant.parse("2026-11-23T12:00:00Z");

    private static final Clock CLOCK =
            Clock.fixed(NOW, ZoneOffset.UTC);

    private static final Instant INACTIVITY_THRESHOLD =
            NOW.minusSeconds(7 * 24 * 60 * 60);

    @Autowired
    private UserSessionRepository userSessionRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    private User user;

    @BeforeEach
    void setUp() {
        transactionTemplate.executeWithoutResult(status -> {
            user = new User(
                    "Pedro Silva",
                    "Pedro",
                    "Silva",
                    CLOCK
            );

            entityManager.persist(user);
            entityManager.flush();
        });
    }

    private UserSession createSession(
            User sessionUser,
            Instant createdAt,
            Instant expiresAt
    ) {
        Clock sessionClock = Clock.fixed(
                createdAt,
                ZoneOffset.UTC
        );

        UserSession session = new UserSession(
                sessionUser,
                "Chrome Windows",
                "192.168.1.10",
                "Mozilla/5.0",
                expiresAt,
                sessionClock
        );

        entityManager.persist(session);
        entityManager.flush();

        return session;
    }

    private UserSession createActiveSession() {
        return createSession(
                user,
                NOW.minusSeconds(86400),
                NOW.plusSeconds(86400)
        );
    }

    private UserSession createRevokedSession() {
        UserSession session = createActiveSession();

        session.revoke(
                SessionRevocationReason.USER_LOGOUT,
                NOW
        );

        entityManager.flush();

        return session;
    }

    @Test
    @DisplayName("Should find session by ID and user ID")
    void test_01() {
        UserSession session = createActiveSession();

        var result = userSessionRepository.findByIdAndUser_Id(
                session.getId(),
                user.getId()
        );

        assertTrue(result.isPresent());
        assertEquals(session.getId(), result.get().getId());
    }

    @Test
    @DisplayName("02 - Should not find session when user does not own it")
    void test_02() {
        UserSession session = createActiveSession();

        User anotherUser = new User(
                "Maria Silva",
                "Maria",
                "Silva",
                CLOCK
        );

        entityManager.persist(anotherUser);
        entityManager.flush();

        var result = userSessionRepository.findByIdAndUser_Id(
                session.getId(),
                anotherUser.getId()
        );

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("Should find all sessions by user ID")
    void test_03() {
        createActiveSession();
        createActiveSession();
        createRevokedSession();

        List<UserSession> sessions =
                userSessionRepository.findAllByUser_Id(user.getId());

        assertEquals(3, sessions.size());
    }

    @Test
    @DisplayName("Should find only non-revoked sessions")
    void test_04() {
        createActiveSession();
        createActiveSession();
        createRevokedSession();

        List<UserSession> sessions =
                userSessionRepository.findAllByUser_IdAndRevokedAtIsNull(
                        user.getId()
                );

        assertEquals(2, sessions.size());

        assertTrue(
                sessions.stream()
                        .allMatch(session -> session.getRevokedAt() == null)
        );
    }

    @Test
    @DisplayName("Should find sessions with expired expiration date")
    void test_05() {
        UserSession expiredSession = createSession(
                user,
                NOW.minusSeconds(86400),
                NOW
        );

        createActiveSession();

        List<UserSession> sessions =
                userSessionRepository.findAllByExpiresAtLessThanEqual(NOW);

        assertTrue(
                sessions.stream()
                        .anyMatch(session ->
                                session.getId().equals(expiredSession.getId())
                        )
        );

        assertFalse(
                sessions.stream()
                        .anyMatch(session ->
                                session.getExpiresAt().isAfter(NOW)
                        )
        );
    }

    @Test
    @DisplayName("Should count active sessions")
    void test_06() {
        createActiveSession();
        createActiveSession();

        long count = userSessionRepository.countActiveSessions(
                user.getId(),
                NOW,
                INACTIVITY_THRESHOLD
        );

        assertEquals(2, count);
    }

    @Test
    @DisplayName("Should not count revoked sessions")
    void test_07() {
        createActiveSession();
        createRevokedSession();

        long count = userSessionRepository.countActiveSessions(
                user.getId(),
                NOW,
                INACTIVITY_THRESHOLD
        );

        assertEquals(1, count);
    }

    @Test
    @DisplayName("Should not count sessions with expired absolute expiration")
    void test_08() {
        createActiveSession();

        createSession(
                user,
                NOW.minusSeconds(86400),
                NOW
        );

        long count = userSessionRepository.countActiveSessions(
                user.getId(),
                NOW,
                INACTIVITY_THRESHOLD
        );

        assertEquals(1, count);
    }

    @Test
    @DisplayName("Should not count sessions inactive for seven days or more")
    void test_09() {
        createActiveSession();

        createSession(
                user,
                INACTIVITY_THRESHOLD,
                NOW.plusSeconds(86400)
        );

        long count = userSessionRepository.countActiveSessions(
                user.getId(),
                NOW,
                INACTIVITY_THRESHOLD
        );

        assertEquals(1, count);
    }

    @Test
    @DisplayName("Should not count sessions belonging to another user")
    void test_10() {
        createActiveSession();

        User anotherUser = new User(
                "Maria Silva",
                "Maria",
                "Silva",
                CLOCK
        );

        entityManager.persist(anotherUser);
        entityManager.flush();

        createSession(
                anotherUser,
                NOW.minusSeconds(86400),
                NOW.plusSeconds(86400)
        );

        long count = userSessionRepository.countActiveSessions(
                user.getId(),
                NOW,
                INACTIVITY_THRESHOLD
        );

        assertEquals(1, count);
    }
}
