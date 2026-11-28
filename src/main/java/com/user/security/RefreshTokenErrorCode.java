package com.user.security;

public enum RefreshTokenErrorCode {
    INVALID_TOKEN,
    EXPIRED_TOKEN,
    REVOKED_TOKEN,
    REUSED_TOKEN,
    REVOKED_SESSION,
    EXPIRED_SESSION,
    INACTIVE_SESSION
}
