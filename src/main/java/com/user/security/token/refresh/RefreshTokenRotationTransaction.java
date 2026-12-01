package com.user.security.token.refresh;

import com.user.identity.entity.RefreshToken;
import com.user.identity.repository.RefreshTokenRepository;
import com.user.identity.repository.UserSessionRepository;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

@Service
public class RefreshTokenRotationTransaction {

    private static final Duration REFRESH_TOKEN_VALIDITY = Duration.ofDays(7);

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserSessionRepository userSessionRepository;
    private final RefreshTokenGenerator refreshTokenGenerator;
    private final EntityManager entityManager;
    private final Clock clock;

    @Autowired
    public RefreshTokenRotationTransaction(
            RefreshTokenRepository refreshTokenRepository,
            UserSessionRepository userSessionRepository,
            RefreshTokenGenerator refreshTokenGenerator,
            EntityManager entityManager) {
        this(refreshTokenRepository, userSessionRepository, refreshTokenGenerator, entityManager, Clock.systemUTC());
    }

    public RefreshTokenRotationTransaction(
            RefreshTokenRepository refreshTokenRepository,
            UserSessionRepository userSessionRepository,
            RefreshTokenGenerator refreshTokenGenerator,
            EntityManager entityManager,
            Clock clock) {
        this.refreshTokenRepository = Objects.requireNonNull(refreshTokenRepository);
        this.userSessionRepository = Objects.requireNonNull(userSessionRepository);
        this.refreshTokenGenerator = Objects.requireNonNull(refreshTokenGenerator);
        this.entityManager = Objects.requireNonNull(entityManager);
        this.clock = Objects.requireNonNull(clock);
    }

    @Transactional
    public RefreshTokenRotationResult rotate(String rawToken){
        if (rawToken == null || rawToken.isBlank()){
            return RefreshTokenRotationResult.failure(RefreshTokenErrorCode.INVALID_TOKEN);
        }

        byte[] tokenHash;

        try {
            tokenHash = refreshTokenGenerator.hash(rawToken);
        } catch (IllegalArgumentException exception){
            return RefreshTokenRotationResult.failure(RefreshTokenErrorCode.INVALID_TOKEN);
        }

        var sessionId = refreshTokenRepository.findSessionIdByTokenHash(tokenHash);

        if (sessionId.isEmpty()){
            return RefreshTokenRotationResult.failure(RefreshTokenErrorCode.INVALID_TOKEN);
        }

        var sessionOptional = userSessionRepository.findByIdForUpdate(sessionId.get());

        if (sessionOptional.isEmpty()){
            return RefreshTokenRotationResult.failure(RefreshTokenErrorCode.INVALID_TOKEN);
        }

        var session = sessionOptional.get();

        var tokenOptional = refreshTokenRepository.findByTokenHashForUpdate(tokenHash);

        if (tokenOptional.isEmpty()){
            return RefreshTokenRotationResult.failure(RefreshTokenErrorCode.INVALID_TOKEN);
        }

        var token = tokenOptional.get();

        if (!token.getSession().getId().equals(session.getId())){
            return RefreshTokenRotationResult.failure(RefreshTokenErrorCode.INVALID_TOKEN);
        }
        if (token.getConsumedAt() != null){
            return RefreshTokenRotationResult.reused(session.getId());
        }
        if (token.getRevokedAt() != null){
            return RefreshTokenRotationResult.failure(RefreshTokenErrorCode.REVOKED_TOKEN);
        }

        var now = Instant.now(clock);

        if (!now.isBefore(token.getExpiresAt())){
            return RefreshTokenRotationResult.failure(RefreshTokenErrorCode.EXPIRED_TOKEN);
        }
        if (session.getRevokedAt() != null){
            return RefreshTokenRotationResult.failure(RefreshTokenErrorCode.REVOKED_SESSION);
        }
        if (!now.isBefore(session.getExpiresAt())){
            return RefreshTokenRotationResult.failure(RefreshTokenErrorCode.EXPIRED_SESSION);
        }
        if (!now.isBefore(session.getLastSeenAt().plus(REFRESH_TOKEN_VALIDITY))){
            return RefreshTokenRotationResult.failure(RefreshTokenErrorCode.INACTIVE_SESSION);
        }

        String newRawToken = refreshTokenGenerator.generate();

        byte[] newTokenHash = refreshTokenGenerator.hash(newRawToken);

        Instant expiresAt = now.plus(REFRESH_TOKEN_VALIDITY).truncatedTo(ChronoUnit.MICROS);

        if (session.getExpiresAt().isBefore(expiresAt)){
            expiresAt = session.getExpiresAt();
        }

        int consumedRows = refreshTokenRepository.consumeIfActive(token.getId(), now);

        if (consumedRows != 1){
            throw new IllegalStateException("Could not consume the active refresh token");
        }

        entityManager.refresh(token);

        RefreshToken replacement = new RefreshToken(
                session,
                newTokenHash,
                expiresAt,
                clock
        );

        replacement = refreshTokenRepository.saveAndFlush(replacement);

        int linkedRows = refreshTokenRepository.linkReplacement(token.getId(), replacement.getId());

        if (linkedRows != 1){
            throw new IllegalStateException("Could not link the replacement refresh token");
        }

        entityManager.refresh(token);

        return RefreshTokenRotationResult.success(new IssuedRefreshToken(newRawToken, expiresAt));
    }
}
