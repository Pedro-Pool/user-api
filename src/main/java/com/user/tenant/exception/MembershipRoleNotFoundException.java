package com.user.tenant.exception;

import com.user.tenant.entity.MembershipRoleId;

import java.util.UUID;

public class MembershipRoleNotFoundException extends RuntimeException {
    public MembershipRoleNotFoundException(MembershipRoleId id) {
        super("Membership role assignment not found: " + id);
    }

    public MembershipRoleNotFoundException(UUID membershipId, UUID roleId) {
        super("Membership role assignment not found. Membership: " + membershipId
        + ", Role: " + roleId);
    }
}
