package com.user.security.authentication;

import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        UUID sessionId
) {
}
