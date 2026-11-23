package com.user.tenant.entity;


import com.user.identity.entity.User;
import jakarta.persistence.*;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "role_permissions")
public class RolePermission {

    @EmbeddedId
    private RolePermissionId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "role_id",
            referencedColumnName = "id",
            insertable = false,
            updatable = false
    )
    private OrganizationRole organizationRole;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "permission_id",
            referencedColumnName = "id",
            insertable = false,
            updatable = false)
    private Permission permission;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "organization_id",
            nullable = false
    )
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by")
    private User assignedBy;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    @Transient
    private Clock clock = Clock.systemUTC();

    protected RolePermission(){}

    public RolePermission(OrganizationRole organizationRole, Permission permission, User assignedBy) {
        this(organizationRole, permission, assignedBy, Clock.systemUTC());
    }

    public RolePermission(OrganizationRole organizationRole, Permission permission, User assignedBy, Clock clock) {

        this.organizationRole = Objects.requireNonNull(organizationRole, "Organization role is required");

        this.permission = Objects.requireNonNull(permission, "Permission is required");

        this.organization = organizationRole.getOrganization();
        this.assignedBy = assignedBy;

        this.clock = Objects.requireNonNull(clock, "Clock is required");

        this.id = new RolePermissionId(
                organizationRole.getId(),
                permission.getId()
        );

        this.assignedAt = Instant.now(this.clock);
    }

    public RolePermissionId getId() {
        return id;
    }

    public OrganizationRole getOrganizationRole() {
        return organizationRole;
    }

    public Permission getPermission() {
        return permission;
    }

    public Organization getOrganization() {
        return organization;
    }

    public User getAssignedBy() {
        return assignedBy;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }
}
