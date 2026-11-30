package com.user.tenant.exception;

import java.util.UUID;

public class OrganizationMembershipNotFoundException extends RuntimeException {
    public OrganizationMembershipNotFoundException(UUID membershipId) {
        super("Organization membership not found: " + membershipId);
    }

    public OrganizationMembershipNotFoundException(UUID membershipId, UUID userId) {
        super("Organization membership not found for organization: " + membershipId
        + " and user: " + userId);
    }
}
