package com.user.security.session;

public enum SessionRevocationReason {
    USER_LOGOUT,
    USER_LOGOUT_ALL,
    REFRESH_TOKEN_REUSE,
    SESSION_EXPIRED,
    INACTIVITY,
    ADMIN_REVOCATION,
    SECURITY_ACTION,
    PASSWORD_RECOVERY
}
