package com.user.tenant.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class MembershipRoleIdTest {

    @Test
    @DisplayName("Should create valid membership role ID")
    void test_01() {
        UUID membershipId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();

        MembershipRoleId id = new MembershipRoleId(membershipId, roleId);

        assertThat(id.getMembershipId()).isEqualTo(membershipId);
        assertThat(id.getRoleId()).isEqualTo(roleId);
    }

    @Test
    @DisplayName("Should reject null membership ID")
    void test_02() {
        UUID roleId = UUID.randomUUID();

        assertThatNullPointerException()
                .isThrownBy(() -> new MembershipRoleId(null, roleId));
    }

    @Test
    @DisplayName("Should reject null role ID")
    void test_03() {
        UUID membershipId = UUID.randomUUID();

        assertThatNullPointerException()
                .isThrownBy(() -> new MembershipRoleId(membershipId, null));
    }

    @Test
    @DisplayName("Should consider IDs with same values equal")
    void test_04() {
        UUID membershipId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();

        MembershipRoleId first = new MembershipRoleId(membershipId, roleId);
        MembershipRoleId second = new MembershipRoleId(membershipId, roleId);

        assertThat(first).isEqualTo(second);
    }

    @Test
    @DisplayName("Should consider IDs with different values not equal")
    void test_05() {
        MembershipRoleId first = new MembershipRoleId(
                UUID.randomUUID(),
                UUID.randomUUID()
        );

        MembershipRoleId second = new MembershipRoleId(
                UUID.randomUUID(),
                UUID.randomUUID()
        );

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    @DisplayName("Should have same hash code for equal IDs")
    void test_06() {
        UUID membershipId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();

        MembershipRoleId first = new MembershipRoleId(membershipId, roleId);
        MembershipRoleId second = new MembershipRoleId(membershipId, roleId);

        assertThat(first.hashCode()).isEqualTo(second.hashCode());
    }
}
