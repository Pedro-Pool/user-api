package com.user.identity.service;

import java.time.Instant;
import java.util.UUID;

public record PasswordRecoveryChallenge(
        UUID userId,
        String rawToken,
        Instant expiresAt
) {
}
