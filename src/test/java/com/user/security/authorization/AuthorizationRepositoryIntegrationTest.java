package com.user.security.authorization;

import com.user.AbstractPostgresTest;
import com.user.identity.entity.User;
import com.user.tenant.entity.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class AuthorizationRepositoryIntegrationTest extends AbstractPostgresTest {

    private static final Instant NOW =
            Instant.parse("2026-11-30T12:00:00Z");

    private static final Clock CLOCK =
            Clock.fixed(NOW, ZoneOffset.UTC);

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private AuthorizationRepository authorizationRepository;

    private Organization organization;

    private User user;

    private OrganizationMembership membership;

    private OrganizationRole role;

    private Permission permission;

    @BeforeEach
    void setUp() {

        organization = new Organization(
                "Test Organization",
                "test-organization",
                CLOCK
        );

        entityManager.persist(organization);

        user = new User(
                "Test User",
                "Test",
                "User",
                CLOCK
        );

        entityManager.persist(user);

        membership = new OrganizationMembership(
                organization,
                user,
                null,
                CLOCK
        );

        membership.acceptInvitation();

        entityManager.persist(membership);

        role = new OrganizationRole(
                organization,
                "ADMIN",
                "Administrator",
                "Administrator role",
                CLOCK
        );

        entityManager.persist(role);

        permission = new Permission(
                "USER",
                "READ",
                "Read users",
                CLOCK
        );

        entityManager.persist(permission);

        entityManager.flush();
    }
    private void assignRole(
            OrganizationRole organizationRole,
            Instant expiresAt
    ) {

        MembershipRole membershipRole = new MembershipRole(
                membership,
                organizationRole,
                null,
                expiresAt,
                CLOCK
        );

        entityManager.persist(membershipRole);
    }

    private void grantPermission(
            OrganizationRole organizationRole,
            Permission permission
    ) {

        RolePermission rolePermission = new RolePermission(
                organizationRole,
                permission,
                null,
                CLOCK
        );

        entityManager.persist(rolePermission);
    }

    private OrganizationRole createRole(
            String code,
            String name
    ) {

        OrganizationRole newRole = new OrganizationRole(
                organization,
                code,
                name,
                "Test role",
                CLOCK
        );

        entityManager.persist(newRole);

        return newRole;
    }

    private Permission createPermission(
            String resource,
            String action
    ) {

        Permission newPermission = new Permission(
                resource,
                action,
                "Test permission",
                CLOCK
        );

        entityManager.persist(newPermission);

        return newPermission;
    }
    @Test
    @DisplayName("Should return true when user has permission through an assigned role")
    void test_01() {

        assignRole(role, NOW.plusSeconds(3600));
        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertTrue(result);
    }
    @Test
    @DisplayName("Should return true when role has multiple permissions including requested permission")
    void test_02() {

        Permission writePermission = createPermission(
                "USER",
                "WRITE"
        );

        Permission deletePermission = createPermission(
                "USER",
                "DELETE"
        );

        assignRole(role, NOW.plusSeconds(3600));

        grantPermission(role, permission);
        grantPermission(role, writePermission);
        grantPermission(role, deletePermission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertTrue(result);
    }
    @Test
    @DisplayName("Should return true when one of multiple assigned roles grants the requested permission")
    void test_03() {

        OrganizationRole secondRole = createRole(
                "MANAGER",
                "Manager"
        );

        Permission writePermission = createPermission(
                "USER",
                "WRITE"
        );

        assignRole(role, NOW.plusSeconds(3600));
        assignRole(secondRole, NOW.plusSeconds(3600));

        grantPermission(secondRole, permission);
        grantPermission(role, writePermission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertTrue(result);
    }
    @Test
    @DisplayName("Should return true when role assignment has no expiration date")
    void test_04() {

        assignRole(role, null);
        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertTrue(result);
    }
    @Test
    @DisplayName("Should return true when role assignment has not expired")
    void test_05() {

        Instant expiration = NOW.plusSeconds(3600);

        assignRole(role, expiration);
        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertTrue(result);
    }
    @Test
    @DisplayName("Should return false when organization does not exist")
    void test_06() {

        assignRole(role, NOW.plusSeconds(3600));
        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                java.util.UUID.randomUUID(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when organization is suspended")
    void test_07() {

        organization.changeStatus(
                com.user.tenant.enums.OrganizationStatus.SUSPENDED
        );

        assignRole(role, NOW.plusSeconds(3600));
        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when organization is disabled")
    void test_08() {

        organization.changeStatus(
                com.user.tenant.enums.OrganizationStatus.DISABLED
        );

        assignRole(role, NOW.plusSeconds(3600));
        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when user has no membership in organization")
    void test_09() {

        User anotherUser = new User(
                "Another User",
                "Another",
                "User",
                CLOCK
        );

        entityManager.persist(anotherUser);

        assignRole(role, NOW.plusSeconds(3600));
        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                anotherUser.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when membership is pending")
    void test_10() {

        User pendingUser = new User(
                "Pending User",
                "Pending",
                "User",
                CLOCK
        );

        entityManager.persist(pendingUser);

        OrganizationMembership pendingMembership =
                new OrganizationMembership(
                        organization,
                        pendingUser,
                        null,
                        CLOCK
                );

        entityManager.persist(pendingMembership);

        OrganizationRole pendingRole = createRole(
                "PENDING_ROLE",
                "Pending Role"
        );

        MembershipRole membershipRole = new MembershipRole(
                pendingMembership,
                pendingRole,
                null,
                NOW.plusSeconds(3600),
                CLOCK
        );

        entityManager.persist(membershipRole);
        grantPermission(pendingRole, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                pendingUser.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when membership is suspended")
    void test_11() {

        membership.suspend();

        assignRole(role, NOW.plusSeconds(3600));
        grantPermission(role, permission);

        entityManager.flush();


        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when membership has been removed")
    void test_12() {

        membership.remove();

        assignRole(role, NOW.plusSeconds(3600));
        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when user has no assigned roles")
    void test_13() {

        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when role assignment has expired")
    void test_14() {

        Instant assignedAt = NOW.minusSeconds(7200);
        Instant expiration = NOW.minusSeconds(3600);

        MembershipRole expiredAssignment = new MembershipRole(
                membership,
                role,
                null,
                expiration,
                Clock.fixed(assignedAt, ZoneOffset.UTC)
        );

        entityManager.persist(expiredAssignment);

        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when role assignment expires exactly at current instant")
    void test_15() {

        Instant assignedAt = NOW.minusSeconds(3600);

        MembershipRole expiredAssignment = new MembershipRole(
                membership,
                role,
                null,
                NOW,
                Clock.fixed(assignedAt, ZoneOffset.UTC)
        );

        entityManager.persist(expiredAssignment);

        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should not grant permission from another organization")
    void test_16() {

        Organization anotherOrganization = new Organization(
                "Another Organization",
                "another-organization",
                CLOCK
        );
        entityManager.persist(anotherOrganization);

        User anotherUser = new User(
                "Another User",
                "Another",
                "User",
                CLOCK
        );
        entityManager.persist(anotherUser);

        OrganizationMembership anotherMembership = new OrganizationMembership(
                anotherOrganization,
                anotherUser,
                null,
                CLOCK
        );
        anotherMembership.acceptInvitation();
        entityManager.persist(anotherMembership);

        OrganizationRole anotherRole = new OrganizationRole(
                anotherOrganization,
                "ADMIN",
                "Administrator",
                "Administrator role",
                CLOCK
        );
        entityManager.persist(anotherRole);

        MembershipRole anotherAssignment = new MembershipRole(
                anotherMembership,
                anotherRole,
                null,
                NOW.plusSeconds(3600),
                CLOCK
        );
        entityManager.persist(anotherAssignment);

        grantPermission(anotherRole, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when assigned role does not have requested permission")
    void test_17() {

        Permission writePermission = createPermission(
                "USER",
                "WRITE"
        );

        assignRole(role, NOW.plusSeconds(3600));

        grantPermission(role, writePermission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when permission does not exist")
    void test_18() {

        assignRole(role, NOW.plusSeconds(3600));

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.DELETE",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when permission belongs to another role")
    void test_19() {

        OrganizationRole anotherRole = createRole("MANAGER", "Manager");

        assignRole(role, NOW.plusSeconds(3600));
        grantPermission(anotherRole, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when permission belongs to a role from another organization")
    void test_20() {

        assignRole(role, NOW.plusSeconds(3600));

        Organization anotherOrganization = new Organization(
                "Another Organization",
                "another-organization",
                CLOCK
        );
        entityManager.persist(anotherOrganization);

        OrganizationRole anotherRole = new OrganizationRole(
                anotherOrganization,
                "ADMIN",
                "Administrator",
                "Administrator role",
                CLOCK
        );
        entityManager.persist(anotherRole);

        grantPermission(anotherRole, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when another user has the permission")
    void test_21() {

        User anotherUser = new User(
                "Another User",
                "Another",
                "User",
                CLOCK
        );
        entityManager.persist(anotherUser);

        OrganizationMembership anotherMembership = new OrganizationMembership(
                organization,
                anotherUser,
                null,
                CLOCK
        );
        anotherMembership.acceptInvitation();
        entityManager.persist(anotherMembership);

        OrganizationRole anotherRole = createRole("MANAGER", "Manager");

        MembershipRole anotherAssignment = new MembershipRole(
                anotherMembership,
                anotherRole,
                null,
                NOW.plusSeconds(3600),
                CLOCK
        );
        entityManager.persist(anotherAssignment);

        grantPermission(anotherRole, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when permission action does not match")
    void test_22() {

        Permission writePermission = createPermission(
                "USER",
                "WRITE"
        );

        assignRole(role, NOW.plusSeconds(3600));
        grantPermission(role, writePermission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when queried user does not match membership user")
    void test_23() {

        User anotherUser = new User(
                "Another User",
                "Another",
                "User",
                CLOCK
        );
        entityManager.persist(anotherUser);

        assignRole(role, NOW.plusSeconds(3600));
        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                anotherUser.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when queried organization does not match membership organization")
    void test_24() {

        Organization anotherOrganization = new Organization(
                "Another Organization",
                "another-organization",
                CLOCK
        );
        entityManager.persist(anotherOrganization);

        assignRole(role, NOW.plusSeconds(3600));
        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                anotherOrganization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return false when permission code does not match")
    void test_25() {

        assignRole(role, NOW.plusSeconds(3600));
        grantPermission(role, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.UPDATE",
                NOW
        );

        assertFalse(result);
    }
    @Test
    @DisplayName("Should return true when only one of multiple valid roles grants permission")
    void test_26() {

        OrganizationRole anotherRole = createRole("MANAGER", "Manager");

        assignRole(role, NOW.plusSeconds(3600));
        assignRole(anotherRole, NOW.plusSeconds(3600));

        grantPermission(anotherRole, permission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertTrue(result);
    }
    @Test
    @DisplayName("Should return false when all assigned roles are expired or do not grant permission")
    void test_27() {
        OrganizationRole anotherRole = createRole("MANAGER", "Manager");

        Instant assignedAt = NOW.minusSeconds(7200);
        Instant expiredAt = NOW.minusSeconds(3600);

        MembershipRole expiredAssignment = new MembershipRole(
                membership,
                role,
                null,
                expiredAt,
                Clock.fixed(assignedAt, ZoneOffset.UTC)
        );
        entityManager.persist(expiredAssignment);

        MembershipRole validAssignment = new MembershipRole(
                membership,
                anotherRole,
                null,
                NOW.plusSeconds(3600),
                CLOCK
        );
        entityManager.persist(validAssignment);

        Permission writePermission = createPermission("USER", "WRITE");
        grantPermission(anotherRole, writePermission);

        entityManager.flush();

        boolean result = authorizationRepository.existsPermissionForUser(
                user.getId(),
                organization.getId(),
                "USER.READ",
                NOW
        );

        assertFalse(result);
    }
}