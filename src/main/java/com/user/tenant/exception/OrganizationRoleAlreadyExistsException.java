package com.user.tenant.exception;

import java.util.UUID;

public class OrganizationRoleAlreadyExistsException extends RuntimeException {
    public OrganizationRoleAlreadyExistsException(UUID organizationId, String code) {
        super("Organization role already exists: " + code
                + " in organization: " + organizationId);
    }
}
