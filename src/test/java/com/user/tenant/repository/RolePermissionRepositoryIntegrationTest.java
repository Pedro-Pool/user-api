package com.user.tenant.repository;

import com.user.AbstractPostgresTest;
import com.user.tenant.entity.Organization;
import com.user.tenant.entity.OrganizationRole;
import com.user.tenant.entity.Permission;
import com.user.tenant.entity.RolePermission;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class RolePermissionRepositoryIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private OrganizationRoleRepository organizationRoleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("Should persist role permission")
    void test_01() {
        Organization organization = createOrganization();
        OrganizationRole role = createRole(organization);
        Permission permission = createPermission();

        RolePermission rolePermission = rolePermissionRepository.saveAndFlush(
                new RolePermission(role, permission, null)
        );

        assertThat(rolePermission.getId()).isNotNull();
        assertThat(rolePermission.getOrganization().getId())
                .isEqualTo(organization.getId());
        assertThat(rolePermission.getOrganizationRole().getId())
                .isEqualTo(role.getId());
        assertThat(rolePermission.getPermission().getId())
                .isEqualTo(permission.getId());
        assertThat(rolePermission.getAssignedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should find role permission by id")
    void test_02() {
        Organization organization = createOrganization();
        OrganizationRole role = createRole(organization);
        Permission permission = createPermission();

        RolePermission saved = saveRolePermission(role, permission);

        assertThat(rolePermissionRepository.findById(saved.getId()))
                .isPresent();
    }

    @Test
    @DisplayName("Should find role permission with correct associations")
    void test_03() {
        Organization organization = createOrganization();
        OrganizationRole role = createRole(organization);
        Permission permission = createPermission();

        RolePermission saved = saveRolePermission(role, permission);

        RolePermission found = rolePermissionRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(found.getOrganization().getId())
                .isEqualTo(organization.getId());
        assertThat(found.getOrganizationRole().getId())
                .isEqualTo(role.getId());
        assertThat(found.getPermission().getId())
                .isEqualTo(permission.getId());
    }

    @Test
    @DisplayName("Should find all by organization and role")
    void test_04() {
        Organization organization = createOrganization();
        OrganizationRole role = createRole(organization);

        Permission permission1 = createPermission();
        Permission permission2 = createPermission();

        saveRolePermission(role, permission1);
        saveRolePermission(role, permission2);

        Page<RolePermission> result =
                rolePermissionRepository.findAllByOrganization_IdAndOrganizationRole_Id(
                        organization.getId(),
                        role.getId(),
                        PageRequest.of(0, 10)
                );

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should not return permissions from another role")
    void test_05() {
        Organization organization = createOrganization();

        OrganizationRole role1 = createRole(organization);
        OrganizationRole role2 = createRole(organization);

        Permission permission1 = createPermission();
        Permission permission2 = createPermission();

        saveRolePermission(role1, permission1);
        saveRolePermission(role2, permission2);

        Page<RolePermission> result =
                rolePermissionRepository.findAllByOrganization_IdAndOrganizationRole_Id(
                        organization.getId(),
                        role1.getId(),
                        PageRequest.of(0, 10)
                );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().getOrganizationRole().getId())
                .isEqualTo(role1.getId());
    }

    @Test
    @DisplayName("Should not return permissions from another organization")
    void test_06() {
        Organization organization1 = createOrganization();
        Organization organization2 = createOrganization();

        OrganizationRole role1 = createRole(organization1);
        OrganizationRole role2 = createRole(organization2);

        Permission permission1 = createPermission();
        Permission permission2 = createPermission();

        saveRolePermission(role1, permission1);
        saveRolePermission(role2, permission2);

        Page<RolePermission> result =
                rolePermissionRepository.findAllByOrganization_IdAndOrganizationRole_Id(
                        organization1.getId(),
                        role1.getId(),
                        PageRequest.of(0, 10)
                );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().getOrganization().getId())
                .isEqualTo(organization1.getId());
    }

    @Test
    @DisplayName("Should find specific role permission")
    void test_07() {
        Organization organization = createOrganization();
        OrganizationRole role = createRole(organization);
        Permission permission = createPermission();

        RolePermission saved = saveRolePermission(role, permission);

        assertThat(
                rolePermissionRepository
                        .findByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                                organization.getId(),
                                role.getId(),
                                permission.getId()
                        )
        )
                .isPresent()
                .get()
                .extracting(RolePermission::getId)
                .isEqualTo(saved.getId());
    }

    @Test
    @DisplayName("Should return empty when role permission does not exist")
    void test_08() {
        Organization organization = createOrganization();
        OrganizationRole role = createRole(organization);

        Permission permission = createPermission();

        assertThat(
                rolePermissionRepository
                        .findByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                                organization.getId(),
                                role.getId(),
                                permission.getId()
                        )
        ).isEmpty();
    }

    @Test
    @DisplayName("Should check if role has permission")
    void test_09() {
        Organization organization = createOrganization();
        OrganizationRole role = createRole(organization);
        Permission permission = createPermission();

        saveRolePermission(role, permission);

        assertThat(
                rolePermissionRepository
                        .existsByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                                organization.getId(),
                                role.getId(),
                                permission.getId()
                        )
        ).isTrue();
    }

    @Test
    @DisplayName("Should return false when role does not have permission")
    void test_10() {
        Organization organization = createOrganization();
        OrganizationRole role = createRole(organization);
        Permission permission = createPermission();

        assertThat(
                rolePermissionRepository
                        .existsByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                                organization.getId(),
                                role.getId(),
                                permission.getId()
                        )
        ).isFalse();
    }

    @Test
    @DisplayName("Should find all role permissions by organization")
    void test_11() {
        Organization organization = createOrganization();

        OrganizationRole role1 = createRole(organization);
        OrganizationRole role2 = createRole(organization);

        saveRolePermission(role1, createPermission());
        saveRolePermission(role2, createPermission());

        Page<RolePermission> result =
                rolePermissionRepository.findAllByOrganization_Id(
                        organization.getId(),
                        PageRequest.of(0, 10)
                );

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should apply pagination")
    void test_12() {
        Organization organization = createOrganization();
        OrganizationRole role = createRole(organization);

        saveRolePermission(role, createPermission());
        saveRolePermission(role, createPermission());
        saveRolePermission(role, createPermission());

        Page<RolePermission> result =
                rolePermissionRepository.findAllByOrganization_Id(
                        organization.getId(),
                        PageRequest.of(0, 2, Sort.by("assignedAt").ascending())
                );

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.hasNext()).isTrue();
    }

    @Test
    @DisplayName("Should return empty page when organization has no permissions")
    void test_13() {
        Organization organization = createOrganization();

        Page<RolePermission> result =
                rolePermissionRepository.findAllByOrganization_Id(
                        organization.getId(),
                        PageRequest.of(0, 10)
                );

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    @Test
    @DisplayName("Should reject duplicate role permission")
    void test_14() {
        Organization organization = createOrganization();
        OrganizationRole role = createRole(organization);
        Permission permission = createPermission();

        saveRolePermission(role, permission);

        entityManager.clear();

        assertThatThrownBy(() -> {
            entityManager.persist(
                    new RolePermission(role, permission, null)
            );

            entityManager.flush();
        }).isInstanceOf(PersistenceException.class);
    }

    @Test
    @DisplayName("Should allow same permission for different roles")
    void test_15() {
        Organization organization = createOrganization();

        OrganizationRole role1 = createRole(organization);
        OrganizationRole role2 = createRole(organization);

        Permission permission = createPermission();

        saveRolePermission(role1, permission);
        saveRolePermission(role2, permission);

        assertThat(rolePermissionRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should allow different permissions for same role")
    void test_16() {
        Organization organization = createOrganization();
        OrganizationRole role = createRole(organization);

        Permission permission1 = createPermission();
        Permission permission2 = createPermission();

        saveRolePermission(role, permission1);
        saveRolePermission(role, permission2);

        assertThat(rolePermissionRepository.count()).isEqualTo(2);
    }

    private Organization createOrganization() {
        Organization organization = new Organization(
                "Organization " + UUID.randomUUID(),
                "org-" + UUID.randomUUID()
        );

        return organizationRepository.saveAndFlush(organization);
    }

    private OrganizationRole createRole(Organization organization) {
        OrganizationRole role = new OrganizationRole(
                organization,
                "ROLE_" + UUID.randomUUID().toString().substring(0, 8),
                "Administrator",
                "Administrative role"
        );

        return organizationRoleRepository.saveAndFlush(role);
    }

    private Permission createPermission() {
        String suffix = UUID.randomUUID().toString();

        Permission permission = new Permission(
                "resource." + suffix,
                "resource." + suffix,
                "read",
                "Read resource"
        );

        return permissionRepository.saveAndFlush(permission);
    }

    private RolePermission saveRolePermission(
            OrganizationRole role,
            Permission permission
    ) {
        return rolePermissionRepository.saveAndFlush(
                new RolePermission(role, permission, null)
        );
    }
}