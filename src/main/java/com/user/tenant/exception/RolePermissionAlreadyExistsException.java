package com.user.tenant.exception;

import java.util.UUID;

public class RolePermissionAlreadyExistsException extends RuntimeException {
    public RolePermissionAlreadyExistsException(UUID roleId, UUID permissionId  ) {
        super("Permission " + permissionId + " is already assigned to role " + roleId);
    }
}
