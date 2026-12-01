package com.user.tenant.exception;

import java.util.UUID;

public class OrganizationRoleNotFoundException extends RuntimeException {
    public OrganizationRoleNotFoundException(UUID roleId) {
        super("Organization role not found: " + roleId);
    }

    public OrganizationRoleNotFoundException(UUID organizationId, String code) {
        super("Organization role not found: " + code
        + " in organization: " + organizationId);
    }
}
