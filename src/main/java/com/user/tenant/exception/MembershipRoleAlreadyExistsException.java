package com.user.tenant.exception;

import java.util.UUID;

public class MembershipRoleAlreadyExistsException extends RuntimeException {
    public MembershipRoleAlreadyExistsException(UUID membershipId, UUID roleId) {
        super("Role " + roleId + " is already assigned to membership " + membershipId);
    }
}
