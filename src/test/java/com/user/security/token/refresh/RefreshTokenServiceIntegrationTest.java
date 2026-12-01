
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

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RefreshTokenServiceIntegrationTest extends AbstractPostgresTest {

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
    private PlatformTransactionManager transactionManager;

    private UUID sessionId;

    @BeforeEach
    void setUp() {
        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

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
        });
    }


    @Test
    @DisplayName("Should rotate an active refresh token")
    void test_01() {
        UserSession session = userSessionRepository.findById(sessionId)
                .orElseThrow();

        IssuedRefreshToken initialToken =
                refreshTokenService.issue(session);

        RefreshTokenRotationResult result =
                refreshTokenService.rotate(initialToken.rawToken());

        assertThat(result.isSuccessful()).isTrue();
        assertThat(result.errorCode()).isNull();
        assertThat(result.sessionRevocationRequired()).isFalse();

        IssuedRefreshToken rotatedToken = result.issuedToken();

        assertThat(rotatedToken).isNotNull();
        assertThat(rotatedToken.rawToken())
                .isNotEqualTo(initialToken.rawToken());

        RefreshToken previousToken = refreshTokenRepository
                .findByTokenHash(
                        refreshTokenGenerator.hash(initialToken.rawToken())
                )
                .orElseThrow();

        RefreshToken newToken = refreshTokenRepository
                .findByTokenHash(
                        refreshTokenGenerator.hash(rotatedToken.rawToken())
                )
                .orElseThrow();

        assertThat(previousToken.getConsumedAt()).isNotNull();

        assertThat(previousToken.getReplacedBy())
                .isNotNull()
                .extracting(RefreshToken::getId)
                .isEqualTo(newToken.getId());

        assertThat(newToken.getSession().getId())
                .isEqualTo(sessionId);

        assertThat(newToken.getFamilyId())
                .isEqualTo(previousToken.getFamilyId());

        assertThat(newToken.getTokenHash())
                .isNotEqualTo(previousToken.getTokenHash());

        assertThat(newToken.getExpiresAt())
                .isAfter(Instant.now());

        UserSession persistedSession = userSessionRepository
                .findById(sessionId)
                .orElseThrow();

        assertThat(persistedSession.getRevokedAt()).isNull();
        assertThat(persistedSession.getRevocationReason()).isNull();
    }

    @Test
    @DisplayName("Should revoke session when refresh token is reused")
    void test_02() {
        UserSession session = userSessionRepository.findById(sessionId)
                .orElseThrow();

        IssuedRefreshToken initialToken =
                refreshTokenService.issue(session);

        RefreshTokenRotationResult firstRotation =
                refreshTokenService.rotate(initialToken.rawToken());

        assertThat(firstRotation.isSuccessful()).isTrue();

        IssuedRefreshToken rotatedToken = firstRotation.issuedToken();

        RefreshTokenRotationResult reuseResult =
                refreshTokenService.rotate(initialToken.rawToken());

        assertThat(reuseResult.isSuccessful()).isFalse();
        assertThat(reuseResult.errorCode())
                .isEqualTo(RefreshTokenErrorCode.REUSED_TOKEN);
        assertThat(reuseResult.sessionRevocationRequired()).isTrue();
        assertThat(reuseResult.sessionId()).isEqualTo(sessionId);

        UserSession revokedSession = userSessionRepository
                .findById(sessionId)
                .orElseThrow();

        assertThat(revokedSession.getRevokedAt()).isNotNull();
        assertThat(revokedSession.getRevocationReason())
                .isEqualTo(SessionRevocationReason.REFRESH_TOKEN_REUSE);

        RefreshToken persistedRotatedToken = refreshTokenRepository
                .findByTokenHash(
                        refreshTokenGenerator.hash(rotatedToken.rawToken())
                )
                .orElseThrow();

        assertThat(persistedRotatedToken.getRevokedAt()).isNotNull();

        RefreshToken persistedInitialToken = refreshTokenRepository
                .findByTokenHash(
                        refreshTokenGenerator.hash(initialToken.rawToken())
                )
                .orElseThrow();

        assertThat(persistedInitialToken.getConsumedAt()).isNotNull();
    }

}
