package com.user.security.authorization;

import java.util.UUID;

public interface AuthorizationService {

    boolean hasPermission(
            UUID userId,
            UUID organizationId,
            String permissionCode
    );

    void requirePermission(
            UUID userId,
            UUID organizationId,
            String permissionCode
    );
}
