package com.user.tenant.exception;

import com.user.tenant.enums.MembershipStatus;

public class OrganizationMembershipNotActiveException extends RuntimeException {
    public OrganizationMembershipNotActiveException(MembershipStatus status) {
        super("Only active memberships can receive roles. Current status: " + status);
    }
}
