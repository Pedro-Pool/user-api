package com.user.security.token.refresh;


import com.user.identity.entity.RefreshToken;
import com.user.identity.entity.UserSession;
import com.user.identity.repository.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

@Service
public class RefreshTokenService {

    private static final Duration REFRESH_TOKEN_VALIDITY = Duration.ofDays(7);

    private static final Duration SESSION_INACTIVITY_LIMIT = Duration.ofDays(7);

    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenGenerator refreshTokenGenerator;
    private final RefreshTokenRotationTransaction rotationTransaction;
    private final RefreshTokenReuseHandler reuseHandler;
    private final Clock clock;

    @Autowired
    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            RefreshTokenGenerator refreshTokenGenerator,
            RefreshTokenRotationTransaction rotationTransaction,
            RefreshTokenReuseHandler reuseHandler) {
        this(
                refreshTokenRepository,
                refreshTokenGenerator,
                rotationTransaction,
                reuseHandler,
                Clock.systemUTC());
    }

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            RefreshTokenGenerator refreshTokenGenerator,
            RefreshTokenRotationTransaction rotationTransaction,
            RefreshTokenReuseHandler reuseHandler,
            Clock clock) {

        this.refreshTokenRepository = Objects.requireNonNull(refreshTokenRepository);
        this.refreshTokenGenerator = Objects.requireNonNull(refreshTokenGenerator);
        this.rotationTransaction = Objects.requireNonNull(rotationTransaction);
        this.reuseHandler = Objects.requireNonNull(reuseHandler);
        this.clock = Objects.requireNonNull(clock);
    }
    @Transactional
    public IssuedRefreshToken issue(UserSession session){
        Objects.requireNonNull(session, "Session must not be null");

        Instant now = Instant.now(clock);

        validateSession(session, now);

        String rawToken = refreshTokenGenerator.generate();

        byte[] tokenHash = refreshTokenGenerator.hash(rawToken);

        Instant refreshTokenExpiration = now.plus(REFRESH_TOKEN_VALIDITY);

        Instant expiresAt = refreshTokenExpiration.isBefore(
                session.getExpiresAt()
        ) ? refreshTokenExpiration : session.getExpiresAt();

        RefreshToken refreshToken = new RefreshToken(
                session,
                tokenHash,
                expiresAt,
                clock
        );

        refreshTokenRepository.save(refreshToken);

        return new IssuedRefreshToken(rawToken, expiresAt);
    }

    public RefreshTokenRotationResult rotate(String rawToken){
        RefreshTokenRotationResult result = rotationTransaction.rotate(rawToken);

        if (result.sessionRevocationRequired()){
            reuseHandler.revokeSession(result.sessionId());
        }

        return result;
    }

    private void validateSession(UserSession session, Instant now){
        if (session.getId() == null){
            throw new IllegalArgumentException("Session must be persisted before issuing a refresh token");
        }

        if (session.getRevokedAt() != null){
            throw new IllegalStateException("Cannot issue refresh token for a revoked session");
        }

        if (!now.isBefore(session.getExpiresAt())){
            throw new IllegalStateException("Cannot issue refresh token for an expired session");
        }

        Instant inactivityExpiration = session.getLastSeenAt().plus(SESSION_INACTIVITY_LIMIT);

        if (!now.isBefore(inactivityExpiration)){
            throw new IllegalStateException("Cannot issue refresh token for an inactive session");
        }
    }
}
