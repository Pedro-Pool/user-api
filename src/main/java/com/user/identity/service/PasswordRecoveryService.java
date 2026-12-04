package com.user.identity.service;

import com.user.identity.entity.PasswordRecoveryToken;
import com.user.identity.entity.User;
import com.user.identity.entity.UserCredential;
import com.user.identity.entity.UserEmail;
import com.user.identity.exception.PasswordValidationException;
import com.user.identity.repository.*;
import com.user.identity.validation.password.RegistrationPasswordValidation;
import com.user.security.session.SessionRevocationReason;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.*;

@Service
public class PasswordRecoveryService {

    private static final int TOKEN_BYTES = 32;
    private static final long TOKEN_VALIDITY_SECONDS = 900;

    private final SecureRandom secureRandom = new SecureRandom();
    private final PasswordRecoveryTokenRepository tokenRepository;
    private final UserCredentialRepository userCredentialRepository;
    private final RegistrationPasswordValidation passwordValidation;
    private final PasswordService passwordService;
    private final UserEmailRepository userEmailRepository;
    private final UserSessionRepository userSessionRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public PasswordRecoveryService(
            PasswordRecoveryTokenRepository tokenRepository,
            UserEmailRepository userEmailRepository,
            UserCredentialRepository userCredentialRepository,
            RegistrationPasswordValidation passwordValidation,
            PasswordService passwordService,
            UserSessionRepository userSessionRepository,
            UserRepository userRepository,
            Clock clock) {

        this.tokenRepository = Objects.requireNonNull(tokenRepository,
                "Password recovery token repository must not be null");

        this.userEmailRepository = Objects.requireNonNull(userEmailRepository,
                "User email repository must not be null");

        this.userCredentialRepository = Objects.requireNonNull(userCredentialRepository,
                "User credential repository must not be null");

        this.passwordValidation = Objects.requireNonNull(passwordValidation,
                "Password validation must not be null");

        this.passwordService = Objects.requireNonNull(passwordService,
                "Password service must not be null");

        this.userSessionRepository = Objects.requireNonNull(userSessionRepository,
                "userSessionRepository must not be null");

        this.userRepository = Objects.requireNonNull(userRepository,
                "UserRepository must not be null");

        this.clock = Objects.requireNonNull(clock, "Clock must not be null");
    }

    @Transactional
    public PasswordRecoveryChallenge createChallenge(String email){
        if (email == null || email.isBlank()){
            throw new IllegalArgumentException("Email is required");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        UserEmail userEmail = userEmailRepository
                .findByNormalizedEmailAndRetiredAtIsNull(normalizedEmail)
                .filter(emailRecord -> emailRecord.getVerifiedAt() != null)
                .orElseThrow(() -> new IllegalArgumentException("Unable to create password recovery challenge"));

        User user = userRepository
                .findByIdAndDeletedAtIsNullForUpdate(userEmail.getUser().getId())
                .orElseThrow(() -> new IllegalStateException("Unable to create password recovery challenge"));

        Instant now = Instant.now(clock);

        List<PasswordRecoveryToken> activeTokens =
                tokenRepository.findAllByUser_IdAndUsedAtIsNullAndRevokedAtIsNull(user.getId());

        activeTokens.forEach(token -> token.revoke(now));

        tokenRepository.flush();

        byte[] rawToken = generateRawToken();
        byte[] tokenHash = hashToken(rawToken);

        Instant expiresAt = now.plusSeconds(TOKEN_VALIDITY_SECONDS);

        PasswordRecoveryToken token = new PasswordRecoveryToken(
                user,
                tokenHash,
                expiresAt,
                clock
        );

        tokenRepository.save(token);

        return new PasswordRecoveryChallenge(user.getId(), encodeToken(rawToken), expiresAt);
    }

    @Transactional
    public void recoverPassword(String encodedToken, String newPassword){
        byte[] rawToken = decodeToken(encodedToken);
        byte[] tokenHash = hashToken(rawToken);

        PasswordRecoveryToken initialToken = tokenRepository
                .findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired token"));

        UUID userId = initialToken.getUser().getId();

        User user = userRepository
                .findByIdAndDeletedAtIsNullForUpdate(userId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired token"));

        PasswordRecoveryToken token = tokenRepository
                .findByTokenHashAndUsedAtIsNullAndRevokedAtIsNull(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired token"));

        Instant now = Instant.now(clock);

        if (!token.isActive(now)){
            throw new IllegalArgumentException("Invalid or expired token");
        }

        var validationResult = passwordValidation.validate(newPassword);

        if (!validationResult.valid()){
            throw new PasswordValidationException(validationResult.errors());
        }

        UserCredential credential = userCredentialRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new IllegalStateException("User credential not found"));

        String newPasswordHash = passwordService.encode(newPassword);

        credential.changePassword(newPasswordHash);

        token.consume(now);

        List<PasswordRecoveryToken> activeTokens =
                tokenRepository.findAllByUser_IdAndUsedAtIsNullAndRevokedAtIsNull(user.getId());

        activeTokens.forEach(activeToken -> activeToken.revoke(now));

        userSessionRepository
                .findAllByUser_IdAndRevokedAtIsNull(user.getId())
                .forEach(session -> session.revoke(
                        SessionRevocationReason.PASSWORD_RECOVERY, now
                ));
    }

    private byte[] generateRawToken(){
        byte[] rawToken = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(rawToken);
        return rawToken;
    }

    private byte[] hashToken(byte[] rawToken){
        Objects.requireNonNull(rawToken, "Raw token must not be null");

        if (rawToken.length != TOKEN_BYTES){
            throw new IllegalArgumentException("Raw token must contain exactly 32 bytes");
        }

        try {
            return MessageDigest.getInstance("SHA-256").digest(rawToken);
        } catch (NoSuchAlgorithmException exception){
            throw new IllegalStateException("SHA-256 algorithm is not available", exception);
        }
    }

    private String encodeToken(byte[] rawToken){
        return Base64.getUrlEncoder().withoutPadding().encodeToString(rawToken);
    }

    private byte[] decodeToken(String encodedToken){
        if (encodedToken == null || !encodedToken.matches("[A-Za-z0-9_-]{43}")){
            throw new IllegalArgumentException("Invalid or expired token");
        }

        try {
            byte[] rawToken = Base64.getUrlDecoder().decode(encodedToken);

            if (rawToken.length != TOKEN_BYTES){
                throw new IllegalArgumentException("Invalid or expired token");
            }

            return rawToken;
        } catch (IllegalArgumentException exception){
            throw new IllegalArgumentException("Invalid or expired token");
        }
    }
}