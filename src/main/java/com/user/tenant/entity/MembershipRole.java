package com.user.tenant.entity;


import com.user.identity.entity.User;
import jakarta.persistence.*;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "membership_roles")
public class MembershipRole {

    @EmbeddedId
    private MembershipRoleId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "organization_id",
            nullable = false
    )
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "membership_id",
            referencedColumnName = "id",
            insertable = false,
            updatable = false
    )
    private OrganizationMembership organizationMembership;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "role_id",
            referencedColumnName = "id",
            insertable = false,
            updatable = false
    )
    private OrganizationRole organizationRole;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by")
    private User assignedBy;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Transient
    private Clock clock = Clock.systemUTC();

    protected MembershipRole(){}

    public MembershipRole(
            OrganizationMembership organizationMembership,
            OrganizationRole organizationRole,
            User assignedBy,
            Instant expiresAt) {
        this(organizationMembership, organizationRole, assignedBy, expiresAt, Clock.systemUTC());
    }

    public MembershipRole(
            OrganizationMembership organizationMembership,
            OrganizationRole organizationRole,
            User assignedBy, Instant expiresAt,
            Clock clock) {

        this.organizationMembership = Objects.requireNonNull(organizationMembership);
        this.organizationRole = Objects.requireNonNull(organizationRole);
        this.organization = organizationMembership.getOrganization();
        this.assignedBy = assignedBy;
        this.clock = Objects.requireNonNull(clock);
        this.assignedAt = Instant.now(clock);

        if (!belongsToSameOrganization(organizationMembership, organizationRole)){
            throw new IllegalArgumentException("Membership and role must belong to the same organization");
        }

        this.id = new MembershipRoleId(
                organizationMembership.getId(),
                organizationRole.getId()
        );

        setExpiresAt(expiresAt);
    }
    private void setExpiresAt(Instant expiresAt){
        if (expiresAt != null && !expiresAt.isAfter(assignedAt)){
            throw new IllegalArgumentException("Expiration must be after assignment");
        }

        this.expiresAt = expiresAt;
    }
    private boolean belongsToSameOrganization(
            OrganizationMembership organizationMembership,
            OrganizationRole organizationRole) {

        Organization membershipOrganization =
                organizationMembership.getOrganization();

        Organization roleOrganization =
                organizationRole.getOrganization();

        if (membershipOrganization == roleOrganization) {
            return true;
        }

        UUID membershipOrganizationId = membershipOrganization.getId();
        UUID roleOrganizationId = roleOrganization.getId();

        return membershipOrganizationId != null
                && membershipOrganizationId.equals(roleOrganizationId);
    }

    public OrganizationMembership getOrganizationMembership() {
        return organizationMembership;
    }

    public OrganizationRole getOrganizationRole() {
        return organizationRole;
    }

    public User getAssignedBy() {
        return assignedBy;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
