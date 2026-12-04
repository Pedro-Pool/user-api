package com.user.identity.service;

import com.user.identity.entity.*;
import com.user.identity.exception.PasswordValidationException;
import com.user.identity.repository.*;
import com.user.identity.validation.password.PasswordValidationResult;
import com.user.identity.validation.password.RegistrationPasswordValidation;
import com.user.security.session.SessionRevocationReason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordRecoveryServiceTest {

    private static final Instant NOW =
            Instant.parse("2026-12-01T15:00:00Z");

    private static final Clock CLOCK =
            Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    private PasswordRecoveryTokenRepository tokenRepository;

    @Mock
    private UserEmailRepository userEmailRepository;

    @Mock
    private UserCredentialRepository userCredentialRepository;

    @Mock
    private RegistrationPasswordValidation passwordValidation;

    @Mock
    private PasswordService passwordService;

    @Mock
    private UserSessionRepository userSessionRepository;

    @Mock
    private  UserRepository userRepository;


    private PasswordRecoveryService passwordRecoveryService;

    private User user;
    private UserEmail userEmail;

    @BeforeEach
    void setUp() {
        user = mock(User.class);
        userEmail = mock(UserEmail.class);

        passwordRecoveryService = new PasswordRecoveryService(
                tokenRepository,
                userEmailRepository,
                userCredentialRepository,
                passwordValidation,
                passwordService,
                userSessionRepository,
                userRepository,
                CLOCK
        );
    }

    private void mockValidTokenLookup(PasswordRecoveryToken token) {
        when(tokenRepository.findByTokenHash(any(byte[].class)))
                .thenReturn(Optional.of(token));

        when(token.getUser()).thenReturn(user);

        when(userRepository.findByIdAndDeletedAtIsNullForUpdate(user.getId()))
                .thenReturn(Optional.of(user));

        when(tokenRepository
                .findByTokenHashAndUsedAtIsNullAndRevokedAtIsNull(any(byte[].class)))
                .thenReturn(Optional.of(token));
    }

    @Test
    @DisplayName("Should create a password recovery challenge")
    void test_01() throws Exception {
        when(user.getId()).thenReturn(UUID.randomUUID());
        when(userEmail.getUser()).thenReturn(user);
        when(userEmail.getVerifiedAt()).thenReturn(NOW);

        when(userEmailRepository
                .findByNormalizedEmailAndRetiredAtIsNull("user@example.com"))
                .thenReturn(Optional.of(userEmail));

        when(userRepository.findByIdAndDeletedAtIsNullForUpdate(user.getId()))
                .thenReturn(Optional.of(user));

        when(tokenRepository
                .findAllByUser_IdAndUsedAtIsNullAndRevokedAtIsNull(user.getId()))
                .thenReturn(List.of());

        PasswordRecoveryChallenge challenge =
                passwordRecoveryService.createChallenge("user@example.com");

        ArgumentCaptor<PasswordRecoveryToken> captor =
                ArgumentCaptor.forClass(PasswordRecoveryToken.class);

        verify(tokenRepository).save(captor.capture());

        PasswordRecoveryToken savedToken = captor.getValue();

        byte[] rawToken = Base64.getUrlDecoder()
                .decode(challenge.rawToken());

        byte[] expectedHash = MessageDigest
                .getInstance("SHA-256")
                .digest(rawToken);

        assertThat(challenge.userId()).isEqualTo(user.getId());
        assertThat(challenge.rawToken()).hasSize(43);
        assertThat(rawToken).hasSize(32);
        assertThat(savedToken.getTokenHash()).containsExactly(expectedHash);
        assertThat(challenge.expiresAt())
                .isEqualTo(NOW.plusSeconds(900));
        assertThat(savedToken.getExpiresAt())
                .isEqualTo(challenge.expiresAt());

        verify(tokenRepository).flush();
    }

    @Test
    @DisplayName("Should normalize email before searching")
    void test_02() {
        when(user.getId()).thenReturn(UUID.randomUUID());
        when(userEmail.getUser()).thenReturn(user);
        when(userEmail.getVerifiedAt()).thenReturn(NOW);

        when(userEmailRepository
                .findByNormalizedEmailAndRetiredAtIsNull("user@example.com"))
                .thenReturn(Optional.of(userEmail));

        when(userRepository.findByIdAndDeletedAtIsNullForUpdate(user.getId()))
                .thenReturn(Optional.of(user));

        when(tokenRepository
                .findAllByUser_IdAndUsedAtIsNullAndRevokedAtIsNull(user.getId()))
                .thenReturn(List.of());

        passwordRecoveryService.createChallenge("  USER@EXAMPLE.COM  ");

        verify(userEmailRepository)
                .findByNormalizedEmailAndRetiredAtIsNull("user@example.com");
    }

    @Test
    @DisplayName("Should revoke previous active recovery tokens")
    void test_03() {
        when(user.getId()).thenReturn(UUID.randomUUID());
        when(userEmail.getUser()).thenReturn(user);
        when(userEmail.getVerifiedAt()).thenReturn(NOW);

        PasswordRecoveryToken previousToken =
                mock(PasswordRecoveryToken.class);

        when(userEmailRepository
                .findByNormalizedEmailAndRetiredAtIsNull("user@example.com"))
                .thenReturn(Optional.of(userEmail));

        when(userRepository.findByIdAndDeletedAtIsNullForUpdate(user.getId()))
                .thenReturn(Optional.of(user));

        when(tokenRepository
                .findAllByUser_IdAndUsedAtIsNullAndRevokedAtIsNull(user.getId()))
                .thenReturn(List.of(previousToken));

        passwordRecoveryService.createChallenge("user@example.com");

        verify(previousToken).revoke(NOW);
        verify(tokenRepository).flush();
        verify(tokenRepository).save(any(PasswordRecoveryToken.class));
    }

    @Test
    @DisplayName("Should reject an email that does not exist")
    void test_04() {

        when(userEmailRepository
                .findByNormalizedEmailAndRetiredAtIsNull("unknown@example.com"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                passwordRecoveryService.createChallenge("unknown@example.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unable to create password recovery challenge");

        verifyNoInteractions(tokenRepository);
    }

    @Test
    @DisplayName("Should reject an unverified email")
    void test_05() {
        when(userEmail.getVerifiedAt()).thenReturn(null);

        when(userEmail.getVerifiedAt()).thenReturn(null);

        when(userEmailRepository
                .findByNormalizedEmailAndRetiredAtIsNull("user@example.com"))
                .thenReturn(Optional.of(userEmail));

        assertThatThrownBy(() ->
                passwordRecoveryService.createChallenge("user@example.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unable to create password recovery challenge");

        verifyNoInteractions(tokenRepository);
    }

    @Test
    @DisplayName("Should reject null email")
    void test_06() {

        assertThatThrownBy(() ->
                passwordRecoveryService.createChallenge(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Email is required");

        verifyNoInteractions(userEmailRepository, tokenRepository);
    }

    @Test
    @DisplayName("Should reject blank email")
    void test_07() {

        assertThatThrownBy(() ->
                passwordRecoveryService.createChallenge("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Email is required");

        verifyNoInteractions(userEmailRepository, tokenRepository);
    }

    @Test
    @DisplayName("Should reject null recovery token")
    void test_08() {

        assertThatThrownBy(() ->
                passwordRecoveryService.recoverPassword(null, "AValidPassword123!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid or expired token");

        verifyNoInteractions(tokenRepository, userCredentialRepository, passwordService);
    }

    @Test
    @DisplayName("Should reject malformed recovery token")
    void test_09() {

        assertThatThrownBy(() ->
                passwordRecoveryService.recoverPassword("invalid-token", "AValidPassword123!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid or expired token");

        verifyNoInteractions(tokenRepository, userCredentialRepository, passwordService);
    }

    @Test
    @DisplayName("Should reject a recovery token that does not exist")
    void test_10() {

        byte[] rawToken = new byte[32];
        String encodedToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(rawToken);

        when(tokenRepository.findByTokenHash(any(byte[].class)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                passwordRecoveryService.recoverPassword(encodedToken, "AValidPassword123!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid or expired token");

        verifyNoInteractions(userCredentialRepository, passwordService);
    }

    @Test
    @DisplayName("Should reject an expired recovery token")
    void test_11() {

        byte[] rawToken = new byte[32];
        String encodedToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(rawToken);

        PasswordRecoveryToken expiredToken = mock(PasswordRecoveryToken.class);

        mockValidTokenLookup(expiredToken);

        when(expiredToken.isActive(NOW)).thenReturn(false);

        assertThatThrownBy(() ->
                passwordRecoveryService.recoverPassword(encodedToken, "AValidPassword123!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid or expired token");

        verify(expiredToken, never()).consume(NOW);
        verifyNoInteractions(userCredentialRepository, passwordService);
    }

    @Test
    @DisplayName("Should successfully recover password")
    void test_12() throws Exception{
        UserSession session = mock(UserSession.class);

        byte[] rawToken = new byte[32];
        String encodedToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(rawToken);

        String newPassword = "AValidPassword123!";
        String newPasswordHash = "encoded-password-hash";

        UserCredential credential = mock(UserCredential.class);
        PasswordRecoveryToken token = mock(PasswordRecoveryToken.class);

        mockValidTokenLookup(token);

        PasswordRecoveryToken anotherToken = mock(PasswordRecoveryToken.class);

        when(userSessionRepository
                .findAllByUser_IdAndRevokedAtIsNull(user.getId()))
                .thenReturn(List.of(session));

        when(token.isActive(NOW)).thenReturn(true);

        when(passwordValidation.validate(newPassword))
                .thenReturn(PasswordValidationResult.success());

        when(userCredentialRepository.findByUser_Id(user.getId()))
                .thenReturn(Optional.of(credential));

        when(passwordService.encode(newPassword))
                .thenReturn(newPasswordHash);

        when(tokenRepository
                .findAllByUser_IdAndUsedAtIsNullAndRevokedAtIsNull(user.getId()))
                .thenReturn(List.of(anotherToken));

        passwordRecoveryService.recoverPassword(encodedToken, newPassword);

        ArgumentCaptor<byte[]> hashCaptor =
                ArgumentCaptor.forClass(byte[].class);

        verify(tokenRepository)
                .findByTokenHashAndUsedAtIsNullAndRevokedAtIsNull(
                        hashCaptor.capture());

        byte[] expectedHash = MessageDigest.getInstance("SHA-256")
                .digest(rawToken);

        assertThat(hashCaptor.getValue()).containsExactly(expectedHash);

        verify(passwordService).encode(newPassword);
        verify(credential).changePassword(newPasswordHash);
        verify(token).consume(NOW);
        verify(anotherToken).revoke(NOW);
        verify(userSessionRepository)
                .findAllByUser_IdAndRevokedAtIsNull(user.getId());

        verify(session).revoke(
                SessionRevocationReason.PASSWORD_RECOVERY,
                NOW
        );
    }

    @Test
    @DisplayName("Should reject an invalid new password")
    void test_13() {

        byte[] rawToken = new byte[32];
        String encodedToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(rawToken);

        PasswordRecoveryToken token = mock(PasswordRecoveryToken.class);

        mockValidTokenLookup(token);

        when(token.isActive(NOW)).thenReturn(true);

        when(passwordValidation.validate("weak"))
                .thenReturn(PasswordValidationResult.failure(
                        List.of("Password is too short")));

        assertThatThrownBy(() ->
                passwordRecoveryService.recoverPassword(encodedToken, "weak"))
                .isInstanceOf(PasswordValidationException.class)
                .satisfies(exception ->
                        assertThat(((PasswordValidationException) exception).getErrors())
                                .containsExactly("Password is too short"));

        verifyNoInteractions(userCredentialRepository, passwordService);
        verify(token, never()).consume(NOW);
    }

    @Test
    @DisplayName("Should reject recovery when user credential does not exist")
    void test_14() {

        byte[] rawToken = new byte[32];
        String encodedToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(rawToken);

        PasswordRecoveryToken token = mock(PasswordRecoveryToken.class);

        mockValidTokenLookup(token);

        when(token.isActive(NOW)).thenReturn(true);

        when(passwordValidation.validate("AValidPassword123!"))
                .thenReturn(PasswordValidationResult.success());

        when(userCredentialRepository.findByUser_Id(user.getId()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                passwordRecoveryService.recoverPassword(
                        encodedToken, "AValidPassword123!"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("User credential not found");

        verifyNoInteractions(passwordService);
        verify(token, never()).consume(NOW);
    }
    @Test
    @DisplayName("Should reject a revoked recovery token")
    void test_15() {

        byte[] rawToken = new byte[32];
        String encodedToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(rawToken);

        PasswordRecoveryToken token = mock(PasswordRecoveryToken.class);

        mockValidTokenLookup(token);

        when(token.isActive(NOW)).thenReturn(false);

        assertThatThrownBy(() ->
                passwordRecoveryService.recoverPassword(
                        encodedToken, "AValidPassword123!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid or expired token");

        verify(token, never()).consume(NOW);
        verifyNoInteractions(userCredentialRepository, passwordService);
    }

    @Test
    @DisplayName("Should reject an already used recovery token")
    void test_16() {

        byte[] rawToken = new byte[32];
        String encodedToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(rawToken);

        when(tokenRepository.findByTokenHash(any(byte[].class)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                passwordRecoveryService.recoverPassword(
                        encodedToken, "AValidPassword123!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid or expired token");

        verifyNoInteractions(userCredentialRepository, passwordService);
    }
}
