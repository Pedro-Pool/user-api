package com.user.security.token.refresh;


import com.user.identity.entity.RefreshToken;
import com.user.identity.entity.UserSession;
import com.user.identity.repository.RefreshTokenRepository;
import com.user.identity.repository.UserSessionRepository;
import com.user.security.session.SessionRevocationReason;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class RefreshTokenReuseHandler {

    private final UserSessionRepository userSessionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    @Autowired
    public RefreshTokenReuseHandler(
            UserSessionRepository userSessionRepository,
            RefreshTokenRepository refreshTokenRepository) {
        this(userSessionRepository, refreshTokenRepository, Clock.systemUTC());
    }

    public RefreshTokenReuseHandler(
            UserSessionRepository userSessionRepository,
            RefreshTokenRepository refreshTokenRepository,
            Clock clock) {
        this.userSessionRepository = Objects.requireNonNull(userSessionRepository);
        this.refreshTokenRepository = Objects.requireNonNull(refreshTokenRepository);
        this.clock = Objects.requireNonNull(clock);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeSession(UUID sessionId){
        Objects.requireNonNull(sessionId, "Session ID cannot be null");

        UserSession session = userSessionRepository
                .findByIdForUpdate(sessionId)
                .orElseThrow(() -> new
                        IllegalStateException("Session associated with reused refresh toke was not found"));

        Instant now = Instant.now(clock);

        if (session.getRevokedAt() == null){
            session.revoke(SessionRevocationReason.REFRESH_TOKEN_REUSE, now);
        }

        for (RefreshToken token :
        refreshTokenRepository
                .findAllBySession_IdAndConsumedAtIsNullAndRevokedAtIsNull(sessionId)){
            token.revoke(now);
        }
    }
}
