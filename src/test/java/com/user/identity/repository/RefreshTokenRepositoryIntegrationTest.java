package com.user.identity.repository;

import com.user.identity.entity.RefreshToken;
import com.user.identity.entity.User;
import com.user.identity.entity.UserSession;
import com.user.AbstractPostgresTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class RefreshTokenRepositoryIntegrationTest extends AbstractPostgresTest {

    private static final Instant NOW =
            Instant.parse("2026-11-26T12:00:00Z");

    private static final Clock CLOCK =
            Clock.fixed(NOW, ZoneOffset.UTC);

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    private User user;
    private UserSession session;

    @BeforeEach
    void setUp() {
        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );

        transactionTemplate.executeWithoutResult(status -> {
            user = new User(
                    "Test User",
                    "Test",
                    "User",
                    CLOCK
            );

            entityManager.persist(user);
            entityManager.flush();

            session = new UserSession(
                    user,
                    "Test Device",
                    "127.0.0.1",
                    "Integration Test",
                    NOW.plusSeconds(30L * 24 * 60 * 60),
                    CLOCK
            );

            entityManager.persist(session);
            entityManager.flush();
        });
    }

    @Test
    @DisplayName("Should find refresh token by hash")
    void test_01() {
        RefreshToken token = createToken(1);

        refreshTokenRepository.saveAndFlush(token);

        Optional<RefreshToken> result =
                refreshTokenRepository.findByTokenHash(token.getTokenHash());

        assertTrue(result.isPresent());
        assertEquals(token.getId(), result.get().getId());
    }

    @Test
    @DisplayName("Should return empty when hash does not exist")
    void test_02() {
        Optional<RefreshToken> result =
                refreshTokenRepository.findByTokenHash(hash(2));

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("Should find all tokens from a session")
    void test_03() {
        RefreshToken first = createToken(3);
        RefreshToken second = createToken(4);

        first.revoke(NOW.plusSeconds(10));
        second.revoke(NOW.plusSeconds(20));

        refreshTokenRepository.saveAllAndFlush(
                List.of(first, second)
        );

        List<RefreshToken> result =
                refreshTokenRepository.findAllBySession_Id(
                        session.getId()
                );

        assertEquals(2, result.size());
    }

    @Test
    @DisplayName("Should find all tokens from a family")
    void test_04() {
        RefreshToken first = createToken(5);
        RefreshToken second = createToken(6);

        first.revoke(NOW.plusSeconds(10));
        second.revoke(NOW.plusSeconds(20));

        refreshTokenRepository.saveAllAndFlush(
                List.of(first, second)
        );

        List<RefreshToken> result =
                refreshTokenRepository.findAllByFamilyId(
                        session.getRefreshTokenFamilyId()
                );

        assertEquals(2, result.size());
    }

    @Test
    @DisplayName("Should find unconsumed and unrevoked tokens")
    void test_05() {
        RefreshToken first = createToken(7);
        RefreshToken second = createToken(8);
        RefreshToken active = createToken(9);

        first.revoke(NOW.plusSeconds(10));
        second.revoke(NOW.plusSeconds(20));

        refreshTokenRepository.saveAllAndFlush(
                List.of(first, second, active)
        );

        List<RefreshToken> result =
                refreshTokenRepository
                        .findAllBySession_IdAndConsumedAtIsNullAndRevokedAtIsNull(
                                session.getId()
                        );

        assertEquals(1, result.size());
        assertEquals(active.getId(), result.getFirst().getId());
    }

    @Test
    @DisplayName("Should find expired tokens")
    void test_06() {
        RefreshToken token = createToken(11);

        refreshTokenRepository.saveAndFlush(token);

        List<RefreshToken> result =
                refreshTokenRepository.findAllByExpiresAtLessThanEqual(
                        NOW.plusSeconds(8L * 24 * 60 * 60)
                );

        assertEquals(1, result.size());
        assertEquals(token.getId(), result.getFirst().getId());
    }

    @Test
    @DisplayName("Should identify an active token")
    void test_07() {
        refreshTokenRepository.saveAndFlush(createToken(12));

        assertTrue(
                refreshTokenRepository.existsActiveTokenBySessionId(
                        session.getId(),
                        NOW
                )
        );
    }

    @Test
    @DisplayName("Should not consider consumed token as active")
    void test_08() {
        RefreshToken token = createToken(13);

        refreshTokenRepository.saveAndFlush(token);

        entityManager.createNativeQuery("""
            UPDATE refresh_tokens
            SET consumed_at = :consumedAt
            WHERE id = :id
            """)
                .setParameter("consumedAt", NOW.plusSeconds(10))
                .setParameter("id", token.getId())
                .executeUpdate();

        entityManager.clear();

        assertFalse(
                refreshTokenRepository.existsActiveTokenBySessionId(
                        session.getId(),
                        NOW.plusSeconds(20)
                )
        );
    }

    @Test
    @DisplayName("Should not consider revoked token as active")
    void test_09() {
        RefreshToken token = createToken(15);
        refreshTokenRepository.saveAndFlush(token);

        token.revoke(NOW.plusSeconds(10));
        refreshTokenRepository.flush();

        assertFalse(
                refreshTokenRepository.existsActiveTokenBySessionId(
                        session.getId(),
                        NOW.plusSeconds(20)
                )
        );
    }

    @Test
    @DisplayName("Should not consider expired token as active")
    void test_10() {
        refreshTokenRepository.saveAndFlush(createToken(16));

        assertFalse(
                refreshTokenRepository.existsActiveTokenBySessionId(
                        session.getId(),
                        NOW.plusSeconds(8L * 24 * 60 * 60)
                )
        );
    }

    @Test
    @DisplayName("Should prevent multiple active tokens in the same session")
    void test_11() {
        refreshTokenRepository.saveAndFlush(createToken(17));

        assertThrows(
                DataIntegrityViolationException.class,
                () -> refreshTokenRepository.saveAndFlush(
                        createToken(18)
                )
        );
    }
    @Test
    @DisplayName("Should find session ID by token hash")
    void test_12() {
        RefreshToken token = createRefreshToken(session, 12);

        entityManager.persist(token);
        entityManager.flush();

        Optional<UUID> result =
                refreshTokenRepository.findSessionIdByTokenHash(
                        token.getTokenHash()
                );

        assertTrue(result.isPresent());
        assertEquals(session.getId(), result.get());
    }
    @Test
    @DisplayName("Should find refresh token by hash with pessimistic lock")
    void test_13() {
        RefreshToken token = createRefreshToken(session, 13);
        entityManager.persist(token);
        entityManager.flush();

        Optional<RefreshToken> result =
                refreshTokenRepository.findByTokenHashForUpdate(token.getTokenHash());

        assertTrue(result.isPresent());
        assertEquals(token.getId(), result.get().getId());
    }
    @Test
    @DisplayName("Should return empty when refresh token hash does not exist")
    void test_14() {
        byte[] unknownHash = hash(14);

        Optional<RefreshToken> result =
                refreshTokenRepository.findByTokenHashForUpdate(unknownHash);

        assertTrue(result.isEmpty());
    }
    @Test
    @DisplayName("Should block concurrent transaction while refresh token is locked")
    void test_15() throws Exception {
        byte[] tokenHash = persistRefreshTokenInNewTransaction(session, 15);

        CountDownLatch lockAcquired = new CountDownLatch(1);
        CountDownLatch releaseLock = new CountDownLatch(1);
        CountDownLatch secondTransactionStarted = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<?> firstTransaction = executor.submit(() ->
                    newTransactionTemplate().executeWithoutResult(status -> {
                        Optional<RefreshToken> result =
                                refreshTokenRepository.findByTokenHashForUpdate(tokenHash);

                        assertTrue(result.isPresent());
                        lockAcquired.countDown();

                        try {
                            assertTrue(releaseLock.await(10, TimeUnit.SECONDS));
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException(e);
                        }
                    })
            );

            assertTrue(lockAcquired.await(5, TimeUnit.SECONDS));

            Future<?> secondTransaction = executor.submit(() ->
                    newTransactionTemplate().executeWithoutResult(status -> {
                        secondTransactionStarted.countDown();

                        Optional<RefreshToken> result =
                                refreshTokenRepository.findByTokenHashForUpdate(tokenHash);

                        assertTrue(result.isPresent());
                    })
            );

            assertTrue(secondTransactionStarted.await(5, TimeUnit.SECONDS));

            Thread.sleep(500);

            assertFalse(secondTransaction.isDone());

            releaseLock.countDown();

            firstTransaction.get(10, TimeUnit.SECONDS);
            secondTransaction.get(10, TimeUnit.SECONDS);
        } finally {
            releaseLock.countDown();
            executor.shutdownNow();
        }
    }
    @Test
    @DisplayName("Should release pessimistic lock after transaction commit")
    void test_16() {
        byte[] tokenHash = persistRefreshTokenInNewTransaction(session, 16);

        newTransactionTemplate().executeWithoutResult(status -> {
            Optional<RefreshToken> result =
                    refreshTokenRepository.findByTokenHashForUpdate(tokenHash);

            assertTrue(result.isPresent());
        });

        Optional<RefreshToken> result =
                newTransactionTemplate().execute(status ->
                        refreshTokenRepository.findByTokenHashForUpdate(tokenHash));

        assertTrue(result.isPresent());
    }
    @Test
    @DisplayName("Should release pessimistic lock after transaction rollback")
    void test_17() {
        byte[] tokenHash = persistRefreshTokenInNewTransaction(session, 17);

        assertThrows(RuntimeException.class, () ->
                newTransactionTemplate().executeWithoutResult(status -> {
                    Optional<RefreshToken> result =
                            refreshTokenRepository.findByTokenHashForUpdate(tokenHash);

                    assertTrue(result.isPresent());

                    throw new RuntimeException("Force rollback");
                })
        );

        Optional<RefreshToken> result =
                newTransactionTemplate().execute(status ->
                        refreshTokenRepository.findByTokenHashForUpdate(tokenHash));

        assertTrue(result.isPresent());
    }

    private RefreshToken createToken(int seed) {
        return new RefreshToken(
                session,
                hash(seed),
                NOW.plusSeconds(7L * 24 * 60 * 60),
                CLOCK
        );
    }

    private RefreshToken createReplacement(int seed) {
        return new RefreshToken(
                session,
                hash(seed),
                NOW.plusSeconds(7L * 24 * 60 * 60),
                CLOCK
        );
    }

    private byte[] hash(int seed) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            return digest.digest(
                    ("refresh-token-" + seed)
                            .getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
    private RefreshToken createRefreshToken(UserSession session, int seed) {
        byte[] tokenHash = new byte[32];
        tokenHash[0] = (byte) seed;

        return new RefreshToken(
                session,
                tokenHash,
                NOW.plusSeconds(3600),
                CLOCK
        );
    }
    private TransactionTemplate newTransactionTemplate() {
        TransactionTemplate template =
                new TransactionTemplate(transactionManager);

        template.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );

        return template;
    }

    private byte[] persistRefreshTokenInNewTransaction(
            UserSession session,
            int seed
    ) {
        return newTransactionTemplate().execute(status -> {
            UserSession managedSession = entityManager.getReference(
                    UserSession.class,
                    session.getId()
            );

            RefreshToken token = createRefreshToken(managedSession, seed);

            entityManager.persist(token);
            entityManager.flush();

            assertTrue(
                    refreshTokenRepository.findByTokenHash(token.getTokenHash()).isPresent()
            );

            return token.getTokenHash();
        });
    }
}
