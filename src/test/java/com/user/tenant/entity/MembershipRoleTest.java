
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
import static org.junit.jupiter.api.Assertions.assertThrows;

class MembershipRoleTest {

    private final Instant fixedInstant =
            Instant.parse("2026-01-01T10:00:00Z");

    private final Clock fixedClock =
            Clock.fixed(fixedInstant, ZoneOffset.UTC);

    private Organization createOrganization() {
        Organization organization =
                new Organization("Organization", "organization");

        ReflectionTestUtils.setField(
                organization,
                "id",
                UUID.randomUUID()
        );

        return organization;
    }

    private OrganizationMembership createMembership(
            Organization organization
    ) {
        return new OrganizationMembership(
                organization,
                createUser(),
                null
        );
    }

    private OrganizationRole createRole(Organization organization) {
        return new OrganizationRole(
                organization,
                "ADMIN",
                "Administrator",
                "Administrator role"
        );
    }

    private User createUser() {
        return new User("Test User", "Test", "User");
    }

    @Test
    @DisplayName("Should create membership role with valid data")
    void test_01() {
        Organization organization = createOrganization();
        OrganizationMembership membership =
                createMembership(organization);
        OrganizationRole role = createRole(organization);

        MembershipRole membershipRole = new MembershipRole(
                membership,
                role,
                null,
                null,
                fixedClock
        );

        assertThat(membershipRole.getOrganizationMembership()).isEqualTo(membership);
        assertThat(membershipRole.getOrganizationRole()).isEqualTo(role);
        assertThat(membershipRole.getAssignedAt()).isEqualTo(fixedInstant);
        assertThat(membershipRole.getExpiresAt()).isNull();
    }

    @Test
    @DisplayName("Should reject null membership")
    void test_02() {
        Organization organization = createOrganization();

        assertThrows(NullPointerException.class, () ->
                new MembershipRole(
                        null,
                        createRole(organization),
                        null,
                        null,
                        fixedClock
                )
        );
    }

    @Test
    @DisplayName("Should reject null role")
    void test_03() {
        Organization organization = createOrganization();

        assertThrows(NullPointerException.class, () ->
                new MembershipRole(
                        createMembership(organization),
                        null,
                        null,
                        null,
                        fixedClock
                )
        );
    }

    @Test
    @DisplayName("Should allow null assigned by")
    void test_04() {
        Organization organization = createOrganization();

        MembershipRole membershipRole = new MembershipRole(
                createMembership(organization),
                createRole(organization),
                null,
                null,
                fixedClock
        );

        assertThat(membershipRole.getAssignedBy()).isNull();
    }

    @Test
    @DisplayName("Should reject null clock")
    void test_05() {
        Organization organization = createOrganization();

        assertThrows(NullPointerException.class, () ->
                new MembershipRole(
                        createMembership(organization),
                        createRole(organization),
                        null,
                        null,
                        null
                )
        );
    }

    @Test
    @DisplayName("Should reject membership and role from different organizations")
    void test_06() {
        Organization firstOrganization = new Organization(
                "First Organization",
                "first-organization"
        );

        Organization secondOrganization = new Organization(
                "Second Organization",
                "second-organization"
        );

        OrganizationMembership membership =
                createMembership(firstOrganization);

        OrganizationRole role = createRole(secondOrganization);

        assertThrows(IllegalArgumentException.class, () ->
                new MembershipRole(
                        membership,
                        role,
                        null,
                        null,
                        fixedClock
                )
        );
    }

    @Test
    @DisplayName("Should allow null expiration")
    void test_07() {
        Organization organization = createOrganization();

        MembershipRole membershipRole = new MembershipRole(
                createMembership(organization),
                createRole(organization),
                null,
                null,
                fixedClock
        );

        assertThat(membershipRole.getExpiresAt()).isNull();
    }

    @Test
    @DisplayName("Should allow future expiration")
    void test_08() {
        Organization organization = createOrganization();

        Instant expiration = fixedInstant.plusSeconds(3600);

        MembershipRole membershipRole = new MembershipRole(
                createMembership(organization),
                createRole(organization),
                null,
                expiration,
                fixedClock
        );

        assertThat(membershipRole.getExpiresAt()).isEqualTo(expiration);
    }

    @Test
    @DisplayName("Should reject expiration before assignment")
    void test_09() {
        Organization organization = createOrganization();

        Instant expiration = fixedInstant.minusSeconds(3600);

        assertThrows(IllegalArgumentException.class, () ->
                new MembershipRole(
                        createMembership(organization),
                        createRole(organization),
                        null,
                        expiration,
                        fixedClock
                )
        );
    }

    @Test
    @DisplayName("Should reject expiration equal to assignment")
    void test_10() {
        Organization organization = createOrganization();

        assertThrows(IllegalArgumentException.class, () ->
                new MembershipRole(
                        createMembership(organization),
                        createRole(organization),
                        null,
                        fixedInstant,
                        fixedClock
                )
        );
    }

    @Test
    @DisplayName("Should use the provided clock for assignment date")
    void test_11() {
        Organization organization = createOrganization();

        MembershipRole membershipRole = new MembershipRole(
                createMembership(organization),
                createRole(organization),
                null,
                null,
                fixedClock
        );

        assertThat(membershipRole.getAssignedAt())
                .isEqualTo(Instant.now(fixedClock));
    }

    @Test
    @DisplayName("Should expose assigned by and expiration data")
    void test_12() {
        Organization organization = createOrganization();
        User assignedBy = createUser();
        Instant expiration = fixedInstant.plusSeconds(7200);

        MembershipRole membershipRole = new MembershipRole(
                createMembership(organization),
                createRole(organization),
                assignedBy,
                expiration,
                fixedClock
        );

        assertThat(membershipRole.getAssignedBy()).isEqualTo(assignedBy);
        assertThat(membershipRole.getAssignedAt()).isEqualTo(fixedInstant);
        assertThat(membershipRole.getExpiresAt()).isEqualTo(expiration);
    }
}
