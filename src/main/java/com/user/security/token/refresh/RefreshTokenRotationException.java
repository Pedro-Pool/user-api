package com.user.security.token.refresh;

import java.util.Objects;

public class RefreshTokenRotationException extends RuntimeException {

    private final RefreshTokenErrorCode errorCode;

    public RefreshTokenRotationException(RefreshTokenErrorCode errorCode) {
        super(Objects.requireNonNull(errorCode, "Error code cannot be null").name());
        this.errorCode = errorCode;
    }

    public RefreshTokenRotationException(RefreshTokenErrorCode errorCode, Throwable cause){
        super(Objects.requireNonNull(errorCode, "Error code cannot be null").name(), cause);
        this.errorCode = errorCode;
    }

    public RefreshTokenErrorCode getErrorCode() {
        return errorCode;
    }
}
