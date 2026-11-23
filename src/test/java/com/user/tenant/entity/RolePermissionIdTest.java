package com.user.tenant.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class RolePermissionIdTest {

    @Test
    @DisplayName("Should create valid role permission ID")
    void test_01() {
        UUID roleId = UUID.randomUUID();
        UUID permissionId = UUID.randomUUID();

        RolePermissionId id = new RolePermissionId(roleId, permissionId);

        assertThat(id.getRoleId()).isEqualTo(roleId);
        assertThat(id.getPermissionId()).isEqualTo(permissionId);
    }

    @Test
    @DisplayName("Should reject null role ID")
    void test_02() {
        UUID permissionId = UUID.randomUUID();

        assertThatNullPointerException()
                .isThrownBy(() -> new RolePermissionId(null, permissionId))
                .withMessage("Role ID is required");
    }

    @Test
    @DisplayName("Should reject null permission ID")
    void test_03() {
        UUID roleId = UUID.randomUUID();

        assertThatNullPointerException()
                .isThrownBy(() -> new RolePermissionId(roleId, null))
                .withMessage("Permission ID is required");
    }

    @Test
    @DisplayName("Should consider IDs with same values equal")
    void test_04() {
        UUID roleId = UUID.randomUUID();
        UUID permissionId = UUID.randomUUID();

        RolePermissionId first = new RolePermissionId(roleId, permissionId);
        RolePermissionId second = new RolePermissionId(roleId, permissionId);

        assertThat(first).isEqualTo(second);
    }

    @Test
    @DisplayName("Should consider IDs with different values not equal")
    void test_05() {
        RolePermissionId first = new RolePermissionId(
                UUID.randomUUID(),
                UUID.randomUUID()
        );

        RolePermissionId second = new RolePermissionId(
                UUID.randomUUID(),
                UUID.randomUUID()
        );

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    @DisplayName("Should have same hash code for equal IDs")
    void test_06() {
        UUID roleId = UUID.randomUUID();
        UUID permissionId = UUID.randomUUID();

        RolePermissionId first = new RolePermissionId(roleId, permissionId);
        RolePermissionId second = new RolePermissionId(roleId, permissionId);

        assertThat(first.hashCode()).isEqualTo(second.hashCode());
    }
}
