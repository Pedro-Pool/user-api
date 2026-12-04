package com.user.security.session;


import com.user.identity.repository.UserSessionRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class UserSessionValidationService {

    private final UserSessionRepository userSessionRepository;
    private final Clock clock;

    public UserSessionValidationService(UserSessionRepository userSessionRepository, Clock clock) {
        this.userSessionRepository = Objects.requireNonNull(userSessionRepository);
        this.clock = Objects.requireNonNull(clock);
    }

    public boolean isActive(UUID userId, UUID sessionId){
        Objects.requireNonNull(userId);
        Objects.requireNonNull(sessionId);

        return userSessionRepository
                .findByIdAndUser_Id(sessionId, userId)
                .filter(session -> session.getRevokedAt() == null)
                .filter(session -> session.getExpiresAt().isAfter(Instant.now(clock)))
                .isPresent();
    }
}
