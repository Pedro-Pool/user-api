package com.user.identity.repository;

import com.user.AbstractPostgresTest;
import com.user.identity.entity.User;
import com.user.identity.entity.UserSession;
import com.user.security.SessionRevocationReason;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class UserSessionRepositoryIntegrationTest extends AbstractPostgresTest {

    private static final Instant NOW =
            Instant.parse("2026-11-23T12:00:00Z");

    private static final Clock CLOCK =
            Clock.fixed(NOW, ZoneOffset.UTC);

    @PersistenceContext
    private EntityManager entityManager;

    private User user;

    @Autowired
    private TransactionTemplate transactionTemplate;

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

    private UserSession createSession() {
        return new UserSession(
                user,
                "Chrome Windows",
                "192.168.1.10",
                "Mozilla/5.0",
                NOW.plusSeconds(3600),
                CLOCK
        );
    }

    @Test
    @DisplayName("Should save session")
    void test_01() {
        UserSession session = createSession();

        entityManager.persist(session);
        entityManager.flush();

        assertNotNull(session.getId());

        UserSession persisted = entityManager.find(
                UserSession.class,
                session.getId()
        );

        assertNotNull(persisted);
        assertEquals(user.getId(), persisted.getUser().getId());
    }

    @Test
    @DisplayName("Should find session by id")
    void test_02() {
        UserSession session = createSession();

        entityManager.persist(session);
        entityManager.flush();

        UUID sessionId = session.getId();

        entityManager.clear();

        UserSession found = entityManager.find(
                UserSession.class,
                sessionId
        );

        assertNotNull(found);
        assertEquals(sessionId, found.getId());
    }

    @Test
    @DisplayName("Should find sessions by user")
    void test_03() {
        UserSession firstSession = createSession();
        UserSession secondSession = new UserSession(
                user,
                "Firefox Linux",
                "192.168.1.11",
                "Firefox/1.0",
                NOW.plusSeconds(7200),
                CLOCK
        );

        entityManager.persist(firstSession);
        entityManager.persist(secondSession);
        entityManager.flush();

        Long count = entityManager.createQuery(
                        """
                        SELECT COUNT(s)
                        FROM UserSession s
                        WHERE s.user.id = :userId
                        """,
                        Long.class
                )
                .setParameter("userId", user.getId())
                .getSingleResult();

        assertEquals(2L, count);
    }

    @Test
    @DisplayName("Should find active sessions")
    void test_04() {
        UserSession activeSession = createSession();
        UserSession revokedSession = new UserSession(
                user,
                "Firefox Linux",
                "192.168.1.11",
                "Firefox/1.0",
                NOW.plusSeconds(7200),
                CLOCK
        );

        entityManager.persist(activeSession);
        entityManager.persist(revokedSession);
        entityManager.flush();

        revokedSession.revoke(
                SessionRevocationReason.USER_LOGOUT,
                NOW.plusSeconds(60)
        );

        entityManager.flush();
        entityManager.clear();

        Long count = entityManager.createQuery(
                        """
                        SELECT COUNT(s)
                        FROM UserSession s
                        WHERE s.user.id = :userId
                        AND s.revokedAt IS NULL
                        """,
                        Long.class
                )
                .setParameter("userId", user.getId())
                .getSingleResult();

        assertEquals(1L, count);
    }

    @Test
    @DisplayName("Should find expired sessions")
    void test_05() {
        UserSession expiredSession = new UserSession(
                user,
                "Chrome Windows",
                "192.168.1.10",
                "Mozilla/5.0",
                NOW.minusSeconds(60),
                Clock.fixed(NOW.minusSeconds(120), ZoneOffset.UTC)
        );

        entityManager.persist(expiredSession);
        entityManager.flush();

        Long count = entityManager.createQuery(
                        """
                        SELECT COUNT(s)
                        FROM UserSession s
                        WHERE s.expiresAt <= :now
                        """,
                        Long.class
                )
                .setParameter("now", NOW)
                .getSingleResult();

        assertEquals(1L, count);
    }

    @Test
    @DisplayName("Should load associated user")
    void test_06() {
        UserSession session = createSession();

        entityManager.persist(session);
        entityManager.flush();

        UUID sessionId = session.getId();

        entityManager.clear();

        UserSession found = entityManager.find(
                UserSession.class,
                sessionId
        );

        assertNotNull(found);
        assertNotNull(found.getUser());
        assertEquals(user.getId(), found.getUser().getId());
    }

    @Test
    @DisplayName("Should persist revocation data")
    void test_07() {
        UserSession session = createSession();

        entityManager.persist(session);
        entityManager.flush();

        Instant revokedAt = NOW.plusSeconds(60);

        session.revoke(
                SessionRevocationReason.USER_LOGOUT,
                revokedAt
        );

        entityManager.flush();

        UUID sessionId = session.getId();

        entityManager.clear();

        UserSession found = entityManager.find(
                UserSession.class,
                sessionId
        );

        assertNotNull(found);
        assertEquals(revokedAt, found.getRevokedAt());
        assertEquals(
                SessionRevocationReason.USER_LOGOUT,
                found.getRevocationReason()
        );
    }

    @Test
    @DisplayName("Should reject session without user")
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void test_08() {
        assertThrows(Exception.class, () ->
                entityManager.createNativeQuery(
                                """
                                INSERT INTO user_sessions (
                                    id,
                                    user_id,
                                    device_name,
                                    ip_address,
                                    user_agent,
                                    created_at,
                                    last_seen_at,
                                    expires_at,
                                    refresh_token_family_id
                                )
                                VALUES (
                                    :id,
                                    NULL,
                                    'Chrome Windows',
                                    '192.168.1.10',
                                    'Mozilla/5.0',
                                    :createdAt,
                                    :lastSeenAt,
                                    :expiresAt,
                                    :familyId
                                )
                                """
                        )
                        .setParameter("id", UUID.randomUUID())
                        .setParameter("createdAt", NOW)
                        .setParameter("lastSeenAt", NOW)
                        .setParameter("expiresAt", NOW.plusSeconds(3600))
                        .setParameter("familyId", UUID.randomUUID())
                        .executeUpdate()
        );
    }

    @Test
    @DisplayName("Should reject expiration before creation")
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void test_09() {
        assertThrows(Exception.class, () ->
                entityManager.createNativeQuery(
                                """
                                INSERT INTO user_sessions (
                                    id,
                                    user_id,
                                    created_at,
                                    last_seen_at,
                                    expires_at,
                                    refresh_token_family_id
                                )
                                VALUES (
                                    :id,
                                    :userId,
                                    :createdAt,
                                    :lastSeenAt,
                                    :expiresAt,
                                    :familyId
                                )
                                """
                        )
                        .setParameter("id", UUID.randomUUID())
                        .setParameter("userId", user.getId())
                        .setParameter("createdAt", NOW)
                        .setParameter("lastSeenAt", NOW)
                        .setParameter("expiresAt", NOW)
                        .setParameter("familyId", UUID.randomUUID())
                        .executeUpdate()
        );
    }

    @Test
    @DisplayName("Should reject inconsistent revocation data")
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void test_10() {
        UUID sessionId = UUID.randomUUID();

        assertThrows(Exception.class, () ->
                entityManager.createNativeQuery(
                                """
                                INSERT INTO user_sessions (
                                    id,
                                    user_id,
                                    created_at,
                                    last_seen_at,
                                    expires_at,
                                    revoked_at,
                                    revocation_reason,
                                    refresh_token_family_id
                                )
                                VALUES (
                                    :id,
                                    :userId,
                                    :createdAt,
                                    :lastSeenAt,
                                    :expiresAt,
                                    :revokedAt,
                                    NULL,
                                    :familyId
                                )
                                """
                        )
                        .setParameter("id", sessionId)
                        .setParameter("userId", user.getId())
                        .setParameter("createdAt", NOW)
                        .setParameter("lastSeenAt", NOW)
                        .setParameter("expiresAt", NOW.plusSeconds(3600))
                        .setParameter("revokedAt", NOW.plusSeconds(60))
                        .setParameter("familyId", UUID.randomUUID())
                        .executeUpdate()
        );

        assertThrows(Exception.class, () ->
                entityManager.createNativeQuery(
                                """
                                INSERT INTO user_sessions (
                                    id,
                                    user_id,
                                    created_at,
                                    last_seen_at,
                                    expires_at,
                                    revoked_at,
                                    revocation_reason,
                                    refresh_token_family_id
                                )
                                VALUES (
                                    :id,
                                    :userId,
                                    :createdAt,
                                    :lastSeenAt,
                                    :expiresAt,
                                    NULL,
                                    'USER_LOGOUT',
                                    :familyId
                                )
                                """
                        )
                        .setParameter("id", UUID.randomUUID())
                        .setParameter("userId", user.getId())
                        .setParameter("createdAt", NOW)
                        .setParameter("lastSeenAt", NOW)
                        .setParameter("expiresAt", NOW.plusSeconds(3600))
                        .setParameter("familyId", UUID.randomUUID())
                        .executeUpdate()
        );
    }
}
