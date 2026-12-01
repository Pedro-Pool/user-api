package com.user.tenant.exception;

import java.util.UUID;

public class PermissionNotFoundException extends RuntimeException {
    public PermissionNotFoundException(UUID permissionId) {
        super("Permission not found with id: " + permissionId);
    }

    public PermissionNotFoundException(String code) {
        super("Permission not found with code: " + code);
    }

    public PermissionNotFoundException(String resource, String action) {
        super("Permission not found for resource: " + resource
        + " and action: " + action);
    }
}
