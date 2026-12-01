package com.user.tenant.entity;

import com.user.identity.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RolePermissionTest {

    @Test
    @DisplayName("Should create role permission successfully")
    void test_01() {
        Organization organization = new Organization("Organization", "organization");

        OrganizationRole role = createOrganizationRole(organization);
        Permission permission = createPermission();

        User assignedBy = new User("Assigned By", "Assigned", "By");

        RolePermission rolePermission = new RolePermission(
                role,
                permission,
                assignedBy
        );

        assertThat(rolePermission.getOrganizationRole()).isSameAs(role);
        assertThat(rolePermission.getPermission()).isSameAs(permission);
        assertThat(rolePermission.getOrganization()).isSameAs(organization);
        assertThat(rolePermission.getAssignedBy()).isSameAs(assignedBy);
        assertThat(rolePermission.getId().getRoleId()).isEqualTo(role.getId());
        assertThat(rolePermission.getId().getPermissionId()).isEqualTo(permission.getId());
        assertThat(rolePermission.getAssignedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should reject null organization role")
    void test_02() {
        Permission permission = createPermission();

        assertThatThrownBy(() ->
                new RolePermission(null, permission, null)
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Organization role is required");
    }

    @Test
    @DisplayName("Should reject null permission")
    void test_03() {
        Organization organization = new Organization("Organization", "organization");
        OrganizationRole role = createOrganizationRole(organization);

        assertThatThrownBy(() ->
                new RolePermission(role, null, null)
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Permission is required");
    }

    @Test
    @DisplayName("Should reject null clock")
    void test_04() {
        Organization organization = new Organization("Organization", "organization");
        OrganizationRole role = createOrganizationRole(organization);
        Permission permission = createPermission();

        assertThatThrownBy(() ->
                new RolePermission(role, permission, null, null)
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Clock is required");
    }

    @Test
    @DisplayName("Should allow null assigned by")
    void test_05() {
        Organization organization = new Organization("Organization", "organization");
        OrganizationRole role = createOrganizationRole(organization);
        Permission permission = createPermission();

        RolePermission rolePermission = new RolePermission(
                role,
                permission,
                null
        );

        assertThat(rolePermission.getAssignedBy()).isNull();
    }

    @Test
    @DisplayName("Should use controlled clock for assigned at")
    void test_06() {
        Organization organization = new Organization("Organization", "organization");
        OrganizationRole role = createOrganizationRole(organization);
        Permission permission = createPermission();

        Instant expectedInstant = Instant.parse("2026-11-22T15:30:00Z");
        Clock clock = Clock.fixed(expectedInstant, ZoneOffset.UTC);

        RolePermission rolePermission = new RolePermission(
                role,
                permission,
                null,
                clock
        );

        assertThat(rolePermission.getAssignedAt()).isEqualTo(expectedInstant);
    }

    private OrganizationRole createOrganizationRole(Organization organization) {
        ReflectionTestUtils.setField(
                organization,
                "id",
                UUID.randomUUID()
        );

        OrganizationRole role = new OrganizationRole(
                organization,
                "ADMIN",
                "Administrator",
                "Administrative role"
        );

        ReflectionTestUtils.setField(
                role,
                "id",
                UUID.randomUUID()
        );

        return role;
    }

    private Permission createPermission() {
        Permission permission = new Permission(
                "user",
                "read",
                "Read users"
        );

        ReflectionTestUtils.setField(permission, "id", UUID.randomUUID());

        return permission;
    }
}