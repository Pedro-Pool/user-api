package com.user.security;

import com.user.AbstractPostgresTest;
import com.user.identity.entity.RefreshToken;
import com.user.identity.entity.User;
import com.user.identity.entity.UserSession;
import com.user.identity.repository.RefreshTokenRepository;
import com.user.identity.repository.UserSessionRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RefreshTokenRotationTransactionIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserSessionRepository userSessionRepository;

    @Autowired
    private RefreshTokenGenerator refreshTokenGenerator;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    RefreshTokenRotationTransaction rotationTransaction;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    private UUID sessionId;
    private UUID initialTokenId;
    private UUID familyId;

    private String initialRawToken;

    @BeforeEach
    void setUp() {
        transactionTemplate = new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {
            User user = new User(
                    "Rotation Test",
                    "Rotation",
                    "Test"
            );

            entityManager.persist(user);
            entityManager.flush();

            UserSession session = new UserSession(
                    user,
                    "Test Device",
                    "127.0.0.1",
                    "Integration Test",
                    Instant.now().plus(30, ChronoUnit.DAYS)
            );

            entityManager.persist(session);
            entityManager.flush();

            sessionId = session.getId();
            familyId = session.getRefreshTokenFamilyId();
        });

        UserSession session = userSessionRepository.findById(sessionId)
                .orElseThrow();

        IssuedRefreshToken issuedToken = refreshTokenService.issue(session);

        initialRawToken = issuedToken.rawToken();

        byte[] tokenHash = refreshTokenGenerator.hash(initialRawToken);

        RefreshToken initialToken = refreshTokenRepository
                .findByTokenHash(tokenHash)
                .orElseThrow();

        initialTokenId = initialToken.getId();
    }
    private void executeNativeUpdate(String sql, Instant timestamp){
        transactionTemplate = new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status ->
                entityManager.createNativeQuery(sql)
                        .setParameter("timestamp", timestamp)
                        .setParameter("tokenId", initialTokenId)
                        .executeUpdate());

        entityManager.clear();
    }

    @Test
    @DisplayName("Should rotate active refresh token successfully")
    void test_01() {
        RefreshTokenRotationResult result =
                rotationTransaction.rotate(initialRawToken);

        assertNotNull(result);
        assertTrue(result.isSuccessful());
        assertNull(result.errorCode());
        assertFalse(result.sessionRevocationRequired());

        IssuedRefreshToken newIssuedToken = result.issuedToken();

        assertNotNull(newIssuedToken);
        assertNotEquals(initialRawToken, newIssuedToken.rawToken());

        byte[] newTokenHash =
                refreshTokenGenerator.hash(newIssuedToken.rawToken());

        RefreshToken oldToken = refreshTokenRepository
                .findById(initialTokenId)
                .orElseThrow();

        RefreshToken newToken = refreshTokenRepository
                .findByTokenHash(newTokenHash)
                .orElseThrow();

        assertNotNull(oldToken.getConsumedAt());
        assertEquals(newToken.getId(), oldToken.getReplacedBy().getId());

        assertEquals(sessionId, newToken.getSession().getId());
        assertEquals(familyId, newToken.getFamilyId());

        assertTrue(newToken.isActiveAt(Instant.now()));
        assertEquals(newIssuedToken.expiresAt(), newToken.getExpiresAt());
    }

    @Test
    @DisplayName("Should reject unknown refresh token")
    void test_02() {
        String unknownRawToken = refreshTokenGenerator.generate();

        long tokensBefore = refreshTokenRepository.count();

        RefreshTokenRotationResult result =
                rotationTransaction.rotate(unknownRawToken);

        assertNotNull(result);
        assertFalse(result.isSuccessful());
        assertNull(result.issuedToken());
        assertEquals(RefreshTokenErrorCode.INVALID_TOKEN, result.errorCode());
        assertFalse(result.sessionRevocationRequired());

        assertEquals(tokensBefore, refreshTokenRepository.count());

        RefreshToken initialToken = refreshTokenRepository
                .findById(initialTokenId)
                .orElseThrow();

        assertNull(initialToken.getConsumedAt());
        assertNull(initialToken.getRevokedAt());
    }
    @Test
    @DisplayName("Should reject expired refresh token")
    void test_03() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        Instant issuedAt = now.minus(2, ChronoUnit.MINUTES);
        Instant expiredAt = now.minus(1, ChronoUnit.MINUTES);

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status ->
                entityManager.createNativeQuery("""
                    UPDATE refresh_tokens
                    SET issued_at = :issuedAt,
                        expires_at = :expiresAt
                    WHERE id = :tokenId
                    """)
                        .setParameter("issuedAt", issuedAt)
                        .setParameter("expiresAt", expiredAt)
                        .setParameter("tokenId", initialTokenId)
                        .executeUpdate()
        );

        entityManager.clear();

        RefreshTokenRotationResult result =
                rotationTransaction.rotate(initialRawToken);

        assertNotNull(result);
        assertFalse(result.isSuccessful());
        assertEquals(RefreshTokenErrorCode.EXPIRED_TOKEN, result.errorCode());
        assertFalse(result.sessionRevocationRequired());

        RefreshToken persistedToken = refreshTokenRepository
                .findById(initialTokenId)
                .orElseThrow();

        assertNull(persistedToken.getConsumedAt());
        assertNull(persistedToken.getRevokedAt());
    }
    @Test
    @DisplayName("Should reject revoked refresh token")
    void test_04() {
        Instant revokedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);

        executeNativeUpdate("""
            UPDATE refresh_tokens
            SET revoked_at = :timestamp
            WHERE id = :tokenId
            """, revokedAt);

        RefreshTokenRotationResult result =
                rotationTransaction.rotate(initialRawToken);

        assertNotNull(result);
        assertFalse(result.isSuccessful());
        assertEquals(RefreshTokenErrorCode.REVOKED_TOKEN, result.errorCode());
        assertFalse(result.sessionRevocationRequired());

        RefreshToken persistedToken = refreshTokenRepository
                .findById(initialTokenId)
                .orElseThrow();

        assertNull(persistedToken.getConsumedAt());
        assertNotNull(persistedToken.getRevokedAt());
    }
    @Test
    @DisplayName("Should detect reused refresh token")
    void test_05() {
        Instant consumedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);

        executeNativeUpdate("""
            UPDATE refresh_tokens
            SET consumed_at = :timestamp
            WHERE id = :tokenId
            """, consumedAt);

        RefreshTokenRotationResult result =
                rotationTransaction.rotate(initialRawToken);

        assertNotNull(result);
        assertFalse(result.isSuccessful());
        assertEquals(RefreshTokenErrorCode.REUSED_TOKEN, result.errorCode());
        assertTrue(result.sessionRevocationRequired());

        assertEquals(1, refreshTokenRepository.findAllBySession_Id(sessionId).size());
    }
}