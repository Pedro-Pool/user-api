package com.user.identity.service;

import com.user.AbstractPostgresTest;
import com.user.identity.entity.*;
import com.user.identity.repository.*;
import com.user.security.session.SessionRevocationReason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import static java.time.Duration.between;
import static java.time.Duration.ofNanos;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@Import(PasswordRecoveryTestClockConfig.class)
class PasswordRecoveryServiceIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private PasswordRecoveryService passwordRecoveryService;

    @MockitoSpyBean
    private PasswordRecoveryTokenRepository tokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserCredentialRepository userCredentialRepository;

    @Autowired
    private PasswordService passwordService;

    @Autowired
    private UserEmailRepository userEmailRepository;

    @MockitoSpyBean
    private UserSessionRepository userSessionRepository;

    @Autowired
    private Clock clock;

    private static final Instant NOW =
            Instant.parse("2026-12-01T20:00:00Z");

    @BeforeEach
    void resetClock() {
        PasswordRecoveryTestClockConfig.reset();
    }

    @Test
    @DisplayName("Should persist only the hash of the password recovery token")
    void test_01() throws Exception {
        UserEmail userEmail = createVerifiedUserEmail();

        PasswordRecoveryChallenge challenge =
                passwordRecoveryService.createChallenge(
                        userEmail.getEmail()
                );

        byte[] rawToken = Base64.getUrlDecoder()
                .decode(challenge.rawToken());

        byte[] expectedHash = MessageDigest.getInstance("SHA-256")
                .digest(rawToken);

        var tokens = tokenRepository.findAllByUser_Id(
                userEmail.getUser().getId()
        );

        assertThat(tokens).hasSize(1);

        PasswordRecoveryToken persistedToken = tokens.getFirst();

        assertThat(persistedToken.getTokenHash())
                .containsExactly(expectedHash);

        assertThat(MessageDigest.isEqual(
                persistedToken.getTokenHash(),
                rawToken
        )).isFalse();

        assertThat(between(
                challenge.expiresAt(),
                persistedToken.getExpiresAt()
        ).abs()).isLessThan(ofNanos(1_000));

        assertThat(persistedToken.getUsedAt()).isNull();
        assertThat(persistedToken.getRevokedAt()).isNull();
        assertThat(persistedToken.isActive(NOW)).isTrue();
    }

    @Test
    @DisplayName("Should rollback previous token revocation when new token creation fails")
    void test_02() {
        UserEmail userEmail = createVerifiedUserEmail();

        passwordRecoveryService.createChallenge(userEmail.getEmail());

        doThrow(new IllegalStateException("Token persistence failed"))
                .when(tokenRepository)
                .save(any(PasswordRecoveryToken.class));

        assertThatThrownBy(() ->
                passwordRecoveryService.createChallenge(userEmail.getEmail())
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Token persistence failed");

        var tokens = tokenRepository.findAllByUser_Id(
                userEmail.getUser().getId()
        );

        assertThat(tokens).hasSize(1);
        assertThat(tokens.getFirst().getRevokedAt()).isNull();
        assertThat(tokens.getFirst().getUsedAt()).isNull();
        assertThat(tokens.getFirst().isActive(NOW)).isTrue();
    }

    @Test
    @DisplayName("Should update password and consume recovery token")
    void test_03() {
        UserEmail userEmail = createVerifiedUserEmail();
        User user = userEmail.getUser();

        UserCredential credential = userCredentialRepository.saveAndFlush(
                new UserCredential(
                        user,
                        passwordService.encode("OldPassword123!"),
                        java.time.Clock.systemUTC()
                )
        );

        credential.requirePasswordChange();
        userCredentialRepository.flush();

        PasswordRecoveryChallenge challenge =
                passwordRecoveryService.createChallenge(userEmail.getEmail());

        Instant previousPasswordChangedAt = credential.getPasswordChangedAt();

        passwordRecoveryService.recoverPassword(
                challenge.rawToken(),
                "NewPassword123!"
        );

        UserCredential updatedCredential = userCredentialRepository
                .findByUser_Id(user.getId())
                .orElseThrow();

        assertThat(passwordService.matches(
                "NewPassword123!",
                updatedCredential.getPasswordHash()
        )).isTrue();

        assertThat(passwordService.matches(
                "OldPassword123!",
                updatedCredential.getPasswordHash()
        )).isFalse();

        assertThat(updatedCredential.getPasswordChangedAt())
                .isAfterOrEqualTo(previousPasswordChangedAt);

        assertThat(updatedCredential.isMustChangePassword()).isFalse();

        var tokens = tokenRepository.findAllByUser_Id(user.getId());

        assertThat(tokens).hasSize(1);
        assertThat(tokens.getFirst().getUsedAt()).isNotNull();
        assertThat(tokens.getFirst().getRevokedAt()).isNull();
    }

    @Test
    @DisplayName("Should rollback password change when token consumption fails")
    void test_04() {
        UserEmail userEmail = createVerifiedUserEmail();
        User user = userEmail.getUser();

        String oldPasswordHash = passwordService.encode("OldPassword123!");

        userCredentialRepository.saveAndFlush(
                new UserCredential(
                        user,
                        oldPasswordHash,
                        java.time.Clock.systemUTC()
                )
        );

        PasswordRecoveryChallenge challenge =
                passwordRecoveryService.createChallenge(userEmail.getEmail());

        doThrow(new IllegalStateException("Token revocation failed"))
                .when(tokenRepository)
                .findAllByUser_IdAndUsedAtIsNullAndRevokedAtIsNull(user.getId());

        assertThatThrownBy(() ->
                passwordRecoveryService.recoverPassword(
                        challenge.rawToken(),
                        "NewPassword123!"
                )
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Token revocation failed");

        UserCredential persistedCredential = userCredentialRepository
                .findByUser_Id(user.getId())
                .orElseThrow();

        assertThat(persistedCredential.getPasswordHash())
                .isEqualTo(oldPasswordHash);

        var tokens = tokenRepository.findAllByUser_Id(user.getId());

        assertThat(tokens).hasSize(1);
        assertThat(tokens.getFirst().getUsedAt()).isNull();
        assertThat(tokens.getFirst().getRevokedAt()).isNull();
        assertThat(tokens.getFirst().isActive(NOW)).isTrue();
    }


    @Test
    @DisplayName("Should revoke other active recovery tokens after password recovery")
    void test_05() throws Exception {
        UserEmail userEmail = createVerifiedUserEmail();
        User user = userEmail.getUser();

        userCredentialRepository.saveAndFlush(
                new UserCredential(
                        user,
                        passwordService.encode("OldPassword123!"),
                        clock
                )
        );

        byte[] rawToken = new byte[32];
        new java.security.SecureRandom().nextBytes(rawToken);

        String encodedToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(rawToken);

        byte[] usedTokenHash = MessageDigest.getInstance("SHA-256")
                .digest(rawToken);

        byte[] otherTokenHash = MessageDigest.getInstance("SHA-256")
                .digest(UUID.randomUUID().toString().getBytes());

        PasswordRecoveryToken usedToken = new PasswordRecoveryToken(
                user,
                usedTokenHash,
                NOW.plusSeconds(900),
                clock
        );

        PasswordRecoveryToken otherToken = new PasswordRecoveryToken(
                user,
                otherTokenHash,
                NOW.plusSeconds(900),
                clock
        );

        tokenRepository.saveAllAndFlush(
                java.util.List.of(usedToken, otherToken)
        );

        passwordRecoveryService.recoverPassword(
                encodedToken,
                "NewPassword123!"
        );

        var tokens = tokenRepository.findAllByUser_Id(user.getId());

        assertThat(tokens).hasSize(2);

        PasswordRecoveryToken persistedUsedToken = tokens.stream()
                .filter(token -> java.util.Arrays.equals(
                        token.getTokenHash(),
                        usedTokenHash
                ))
                .findFirst()
                .orElseThrow();

        PasswordRecoveryToken persistedOtherToken = tokens.stream()
                .filter(token -> java.util.Arrays.equals(
                        token.getTokenHash(),
                        otherTokenHash
                ))
                .findFirst()
                .orElseThrow();

        assertThat(persistedUsedToken.getUsedAt()).isNotNull();
        assertThat(persistedUsedToken.getRevokedAt()).isNull();

        assertThat(persistedOtherToken.getUsedAt()).isNull();
        assertThat(persistedOtherToken.getRevokedAt()).isNotNull();

        assertThatThrownBy(() ->
                passwordRecoveryService.recoverPassword(
                        Base64.getUrlEncoder()
                                .withoutPadding()
                                .encodeToString(
                                        UUID.randomUUID().toString().getBytes()
                                ),
                        "AnotherPassword123!"
                )
        ).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid or expired token");
    }


    @Test
    @DisplayName("Should revoke all user sessions after password recovery")
    void test_06() {
        UserEmail userEmail = createVerifiedUserEmail();
        User user = userEmail.getUser();

        userCredentialRepository.saveAndFlush(
                new UserCredential(
                        user,
                        passwordService.encode("OldPassword123!"),
                        clock
                )
        );

        UserSession firstSession = createSession(user);
        UserSession secondSession = createSession(user);

        UserEmail anotherUserEmail = createVerifiedUserEmail();
        UserSession anotherUserSession = createSession(
                anotherUserEmail.getUser()
        );

        PasswordRecoveryChallenge challenge =
                passwordRecoveryService.createChallenge(userEmail.getEmail());

        passwordRecoveryService.recoverPassword(
                challenge.rawToken(),
                "NewPassword123!"
        );

        UserSession persistedFirstSession = userSessionRepository
                .findById(firstSession.getId())
                .orElseThrow();

        UserSession persistedSecondSession = userSessionRepository
                .findById(secondSession.getId())
                .orElseThrow();

        UserSession persistedAnotherSession = userSessionRepository
                .findById(anotherUserSession.getId())
                .orElseThrow();

        assertThat(persistedFirstSession.getRevokedAt()).isEqualTo(NOW);
        assertThat(persistedFirstSession.getRevocationReason())
                .isEqualTo(SessionRevocationReason.PASSWORD_RECOVERY);

        assertThat(persistedSecondSession.getRevokedAt()).isEqualTo(NOW);
        assertThat(persistedSecondSession.getRevocationReason())
                .isEqualTo(SessionRevocationReason.PASSWORD_RECOVERY);

        assertThat(persistedAnotherSession.getRevokedAt()).isNull();
        assertThat(persistedAnotherSession.getRevocationReason()).isNull();
    }
    @Test
    @DisplayName("Should rollback password recovery when session revocation fails")
    void test_07() {
        UserEmail userEmail = createVerifiedUserEmail();
        User user = userEmail.getUser();

        String oldPasswordHash = passwordService.encode("OldPassword123!");

        userCredentialRepository.saveAndFlush(
                new UserCredential(user, oldPasswordHash, clock)
        );

        UserSession session = createSession(user);

        PasswordRecoveryChallenge challenge =
                passwordRecoveryService.createChallenge(userEmail.getEmail());

        doThrow(new IllegalStateException("Session revocation failed"))
                .when(userSessionRepository)
                .findAllByUser_IdAndRevokedAtIsNull(user.getId());

        assertThatThrownBy(() ->
                passwordRecoveryService.recoverPassword(
                        challenge.rawToken(),
                        "NewPassword123!"
                )
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Session revocation failed");

        UserCredential persistedCredential = userCredentialRepository
                .findByUser_Id(user.getId())
                .orElseThrow();

        assertThat(persistedCredential.getPasswordHash())
                .isEqualTo(oldPasswordHash);

        PasswordRecoveryToken persistedToken = tokenRepository
                .findAllByUser_Id(user.getId())
                .getFirst();

        assertThat(persistedToken.getUsedAt()).isNull();
        assertThat(persistedToken.getRevokedAt()).isNull();
        assertThat(persistedToken.isActive(NOW)).isTrue();

        UserSession persistedSession = userSessionRepository
                .findById(session.getId())
                .orElseThrow();

        assertThat(persistedSession.getRevokedAt()).isNull();
        assertThat(persistedSession.getRevocationReason()).isNull();
    }

    private UserEmail createVerifiedUserEmail() {
        User user = userRepository.saveAndFlush(
                new User("Test", "pedro", "silva")
        );

        UserEmail userEmail = new UserEmail(
                user,
                "recovery-" + UUID.randomUUID() + "@email.com"
        );

        userEmail.verify();

        return userEmailRepository.saveAndFlush(userEmail);
    }
    private UserSession createSession(User user) {
        return userSessionRepository.saveAndFlush(
                new UserSession(
                        user,
                        "Test Device",
                        "127.0.0.1",
                        "Integration Test",
                        NOW.plusSeconds(3600),
                        clock
                )
        );
    }
}
