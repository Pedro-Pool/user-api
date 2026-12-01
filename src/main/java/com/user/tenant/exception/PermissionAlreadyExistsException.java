package com.user.tenant.exception;

public class PermissionAlreadyExistsException extends RuntimeException {
    public PermissionAlreadyExistsException(String code) {
        super("Permission already exists with code: " + code);
    }

    public PermissionAlreadyExistsException(String resource, String action) {
        super("Permission already exists for resource: " + resource
                + " and action: " + action);
    }
}
