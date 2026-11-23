package com.user.tenant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class MembershipRoleId implements Serializable {

    @Column(name = "membership_id")
    private UUID membershipId;

    @Column(name = "role_id")
    private UUID roleId;

    protected MembershipRoleId() {
    }

    public MembershipRoleId(UUID membershipId, UUID roleId) {
        this.membershipId = Objects.requireNonNull(membershipId, "Membership ID is required");
        this.roleId = Objects.requireNonNull(roleId, "Role ID is required");
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }

        if (!(object instanceof MembershipRoleId that)) {
            return false;
        }

        return Objects.equals(membershipId, that.membershipId)
                && Objects.equals(roleId, that.roleId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(membershipId, roleId);
    }

    public UUID getMembershipId() {
        return membershipId;
    }

    public UUID getRoleId() {
        return roleId;
    }
}