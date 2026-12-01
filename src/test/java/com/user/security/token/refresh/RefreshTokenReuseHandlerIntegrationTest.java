package com.user.security.token.refresh;

import com.user.AbstractPostgresTest;
import com.user.identity.entity.RefreshToken;
import com.user.identity.entity.User;
import com.user.identity.entity.UserSession;
import com.user.identity.repository.RefreshTokenRepository;
import com.user.identity.repository.UserSessionRepository;
import com.user.security.session.SessionRevocationReason;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RefreshTokenReuseHandlerIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private RefreshTokenReuseHandler refreshTokenReuseHandler;

    @Autowired
    private UserSessionRepository userSessionRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    private UUID sessionId;
    private UUID activeTokenId;

    @BeforeEach
    void setUp() {
        transactionTemplate = new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {
            User user = new User(
                    "Test User",
                    "Test",
                    "User"
            );

            entityManager.persist(user);
            entityManager.flush();

            UserSession session = new UserSession(
                    user,
                    "Test Device",
                    "127.0.0.1",
                    "JUnit Test",
                    Instant.now().plusSeconds(30L * 24 * 60 * 60)
            );

            entityManager.persist(session);
            entityManager.flush();

            sessionId = session.getId();

            RefreshToken activeToken = new RefreshToken(
                    session,
                    hash(1),
                    session.getExpiresAt()
            );

            entityManager.persist(activeToken);
            entityManager.flush();

            activeTokenId = activeToken.getId();
        });
    }

    @Test
    @DisplayName("Should revoke the session")
    void test_01() {
        refreshTokenReuseHandler.revokeSession(sessionId);

        UserSession session = userSessionRepository.findById(sessionId)
                .orElseThrow();

        assertThat(session.getRevokedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should set refresh token reuse as revocation reason")
    void test_02() {
        refreshTokenReuseHandler.revokeSession(sessionId);

        UserSession session = userSessionRepository.findById(sessionId)
                .orElseThrow();

        assertThat(session.getRevocationReason())
                .isEqualTo(SessionRevocationReason.REFRESH_TOKEN_REUSE);
    }

    @Test
    @DisplayName("Should revoke all active refresh tokens")
    void test_03() {
        refreshTokenReuseHandler.revokeSession(sessionId);

        List<RefreshToken> tokens =
                refreshTokenRepository
                        .findAllBySession_IdAndConsumedAtIsNullAndRevokedAtIsNull(
                                sessionId
                        );

        assertThat(tokens).isEmpty();

        RefreshToken token = refreshTokenRepository.findById(activeTokenId)
                .orElseThrow();

        assertThat(token.getRevokedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should preserve previously consumed refresh tokens")
    void test_04() {

        UUID consumedTokenId = transactionTemplate.execute(status -> {
            Instant now = Instant.now().truncatedTo(
                    java.time.temporal.ChronoUnit.MICROS
            );

            entityManager.createNativeQuery("""
            UPDATE refresh_tokens
            SET consumed_at = :now
            WHERE id = :tokenId
            """)
                    .setParameter("now", now)
                    .setParameter("tokenId", activeTokenId)
                    .executeUpdate();

            entityManager.flush();
            entityManager.clear();

            UserSession session = userSessionRepository.findById(sessionId)
                    .orElseThrow();

            RefreshToken replacement = new RefreshToken(
                    session,
                    hash(2),
                    session.getExpiresAt()
            );

            entityManager.persist(replacement);
            entityManager.flush();

            entityManager.createNativeQuery("""
            UPDATE refresh_tokens
            SET replaced_by_token_id = :replacementId
            WHERE id = :tokenId
            """)
                    .setParameter("replacementId", replacement.getId())
                    .setParameter("tokenId", activeTokenId)
                    .executeUpdate();

            entityManager.flush();

            return activeTokenId;
        });

        refreshTokenReuseHandler.revokeSession(sessionId);

        RefreshToken consumedToken =
                refreshTokenRepository.findById(consumedTokenId)
                        .orElseThrow();

        assertThat(consumedToken.getConsumedAt()).isNotNull();
        assertThat(consumedToken.getRevokedAt()).isNull();
        assertThat(consumedToken.getReplacedBy()).isNotNull();

        RefreshToken replacement =
                refreshTokenRepository.findById(
                        consumedToken.getReplacedBy().getId()
                ).orElseThrow();

        assertThat(replacement.getRevokedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should not change an already revoked session")
    void test_05() {
        Instant originalRevocationTime = Instant.now().plusSeconds(10).truncatedTo(ChronoUnit.MICROS);

        transactionTemplate.executeWithoutResult(status -> {
            UserSession session = userSessionRepository.findById(sessionId)
                    .orElseThrow();

            session.revoke(
                    SessionRevocationReason.USER_LOGOUT,
                    originalRevocationTime
            );
        });

        refreshTokenReuseHandler.revokeSession(sessionId);

        UserSession session = userSessionRepository.findById(sessionId)
                .orElseThrow();

        assertThat(session.getRevokedAt())
                .isEqualTo(originalRevocationTime);

        assertThat(session.getRevocationReason())
                .isEqualTo(SessionRevocationReason.USER_LOGOUT);
    }

    @Test
    @DisplayName("Should persist session revocation in the database")
    void test_06() {
        refreshTokenReuseHandler.revokeSession(sessionId);

        transactionTemplate.executeWithoutResult(status -> {
            entityManager.clear();

            UserSession session = userSessionRepository.findById(sessionId)
                    .orElseThrow();

            assertThat(session.getRevokedAt()).isNotNull();

            assertThat(session.getRevocationReason())
                    .isEqualTo(SessionRevocationReason.REFRESH_TOKEN_REUSE);
        });
    }

    private byte[] hash(int value) {
        byte[] hash = new byte[32];
        new SecureRandom().nextBytes(hash);
        hash[0] = (byte) value;
        return hash;
    }
}
