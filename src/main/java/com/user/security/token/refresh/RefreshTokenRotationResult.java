package com.user.security.token.refresh;

import java.util.Objects;
import java.util.UUID;

public record RefreshTokenRotationResult(
        IssuedRefreshToken issuedToken,
        RefreshTokenErrorCode errorCode,
        boolean sessionRevocationRequired,
        UUID sessionId
) {
    public RefreshTokenRotationResult {
        if (issuedToken != null && errorCode != null){
            throw new IllegalArgumentException("A rotation result cannot contain both a token and an error");
        }
        if (issuedToken == null && errorCode == null){
            throw new IllegalArgumentException("A rotation result must contain a token or an error");
        }

        if (sessionRevocationRequired && errorCode != RefreshTokenErrorCode.REUSED_TOKEN){
            throw new IllegalArgumentException("Session revocation is only required for reused tokens");
        }

        if (errorCode == RefreshTokenErrorCode.REUSED_TOKEN){
            if (!sessionRevocationRequired || sessionId == null){
                throw new IllegalArgumentException("Reused tokens must require session revocation");
            }
        } else if (sessionRevocationRequired || sessionId != null) {
            throw new IllegalArgumentException("Session ID is only allowed for reused tokens");
        }
    }

    public static RefreshTokenRotationResult success(IssuedRefreshToken issuedToken){
        return new RefreshTokenRotationResult(
                Objects.requireNonNull(issuedToken),
                null,
                false,
                null
        );
    }

    public static RefreshTokenRotationResult failure(RefreshTokenErrorCode errorCode){
        if (errorCode == RefreshTokenErrorCode.REUSED_TOKEN){
            throw new IllegalArgumentException("Use reused() for reused refresh token");
        }

        return new RefreshTokenRotationResult(
                null,
                Objects.requireNonNull(errorCode),
                false,
                null
        );
    }

    public static RefreshTokenRotationResult reused(UUID sessionId){
        return new RefreshTokenRotationResult(
                null,
                        RefreshTokenErrorCode.REUSED_TOKEN,
                true,
                Objects.requireNonNull(sessionId)
        );
    }

    public boolean isSuccessful(){
        return issuedToken != null;
    }
}
