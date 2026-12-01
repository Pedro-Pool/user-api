package com.user.security.token.refresh;

import java.time.Instant;
import java.util.Objects;

public record IssuedRefreshToken(
        String rawToken,
        Instant expiresAt
) {
    public IssuedRefreshToken {
        Objects.requireNonNull(rawToken, "Raw token must ne null");
        Objects.requireNonNull(expiresAt, "Expiration must ne null");
    }

    @Override
    public String toString(){
        return "IssuedRefreshToken["+
                "rawToken=[REDACTED]"+
                "expiresAt=" + expiresAt +
                "]";
    }
}
