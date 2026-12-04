package com.user.security.authentication;

import java.util.Objects;
import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        UUID sessionId
) {
    public AuthenticatedUser{
        Objects.requireNonNull(userId, "User ID must not be null");
        Objects.requireNonNull(sessionId, "Session ID must not be null");
    }
}
