package com.user.tenant.exception;

import java.util.UUID;

public class OrganizationNotFoundException extends RuntimeException {
    public OrganizationNotFoundException(UUID organizationId) {
        super("Organization not found: " + organizationId);
    }

    public OrganizationNotFoundException(String slug) {
        super("Organization not found with slug: " + slug);
    }
}
