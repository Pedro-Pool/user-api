package com.user.tenant.exception;

import java.util.UUID;

public class OrganizationMembershipAlreadyExistsException extends RuntimeException {
    public OrganizationMembershipAlreadyExistsException(UUID membershipId, UUID userId) {
      super("Organization membership already exists for organization: " + membershipId
              + " and user: " + userId);
    }
}
