
package com.user.tenant.repository;

import com.user.AbstractPostgresTest;
import com.user.tenant.entity.Organization;
import com.user.tenant.entity.OrganizationRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class OrganizationRoleRepositoryIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private OrganizationRoleRepository roleRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @BeforeEach
    void setUp() {
        roleRepository.deleteAll();
        organizationRepository.deleteAll();
        roleRepository.flush();
        organizationRepository.flush();
    }

    private Organization createOrganization(String slug) {
        Organization organization = new Organization(
                "Organization " + slug,
                slug
        );

        return organizationRepository.saveAndFlush(organization);
    }

    private OrganizationRole createRole(
            Organization organization,
            String code,
            String name
    ) {
        OrganizationRole role = new OrganizationRole(
                organization,
                code,
                name,
                "Description for " + name
        );

        return roleRepository.saveAndFlush(role);
    }

    private Pageable page(int number, int size) {
        return PageRequest.of(
                number,
                size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                )
        );
    }
    @Test
    @DisplayName("Should save organization role and generate UUID")
    void test_01() {
        Organization organization = createOrganization("org-one");

        OrganizationRole role = createRole(
                organization,
                "ADMIN",
                "Administrator"
        );

        assertNotNull(role.getId());
        assertEquals("ADMIN", role.getCode());
        assertEquals("Administrator", role.getName());
    }
    @Test
    @DisplayName("Should find organization role by ID")
    void test_02() {
        Organization organization = createOrganization("org-two");

        OrganizationRole role = createRole(
                organization,
                "ADMIN",
                "Administrator"
        );

        OrganizationRole found = roleRepository.findById(role.getId())
                .orElseThrow();

        assertEquals(role.getId(), found.getId());
        assertEquals("ADMIN", found.getCode());
    }
    @Test
    @DisplayName("Should persist organization relationship")
    void test_03() {
        Organization organization = createOrganization("org-three");

        OrganizationRole role = createRole(
                organization,
                "MANAGER",
                "Manager"
        );

        OrganizationRole found = roleRepository.findById(role.getId())
                .orElseThrow();

        assertEquals(organization.getId(),
                found.getOrganization().getId());
    }
    @Test
    @DisplayName("Should find role by organization and code")
    void test_04() {
        Organization organization = createOrganization("org-four");

        createRole(organization, "ADMIN", "Administrator");

        OrganizationRole found = roleRepository
                .findByOrganization_IdAndCode(
                        organization.getId(),
                        "ADMIN"
                )
                .orElseThrow();

        assertEquals("ADMIN", found.getCode());
    }
    @Test
    @DisplayName("Should return empty when role code does not exist")
    void test_05() {
        Organization organization = createOrganization("org-five");

        assertTrue(roleRepository
                .findByOrganization_IdAndCode(
                        organization.getId(),
                        "UNKNOWN"
                )
                .isEmpty());
    }
    @Test
    @DisplayName("Should return true when role code exists")
    void test_06() {
        Organization organization = createOrganization("org-six");

        createRole(organization, "ADMIN", "Administrator");

        assertTrue(roleRepository.existsByOrganization_IdAndCode(
                organization.getId(),
                "ADMIN"
        ));
    }
    @Test
    @DisplayName("Should return false when role code does not exist")
    void test_07() {
        Organization organization = createOrganization("org-seven");

        assertFalse(roleRepository.existsByOrganization_IdAndCode(
                organization.getId(),
                "UNKNOWN"
        ));
    }
    @Test
    @DisplayName("Should list roles belonging to an organization")
    void test_08() {
        Organization organization = createOrganization("org-eight");

        createRole(organization, "ADMIN", "Administrator");
        createRole(organization, "MANAGER", "Manager");

        Page<OrganizationRole> result =
                roleRepository.findAllByOrganization_Id(
                        organization.getId(),
                        page(0, 20)
                );

        assertEquals(2, result.getTotalElements());
    }
    @Test
    @DisplayName("Should not return roles from another organization")
    void test_09() {
        Organization organizationOne = createOrganization("org-nine-a");
        Organization organizationTwo = createOrganization("org-nine-b");

        createRole(organizationOne, "ADMIN", "Administrator");
        createRole(organizationTwo, "MANAGER", "Manager");

        Page<OrganizationRole> result =
                roleRepository.findAllByOrganization_Id(
                        organizationOne.getId(),
                        page(0, 20)
                );

        assertEquals(1, result.getTotalElements());
        assertEquals("ADMIN", result.getContent().getFirst().getCode());
    }
    @Test
    @DisplayName("Should filter system roles")
    void test_10() {
        Organization organization = createOrganization("org-ten");

        OrganizationRole systemRole = createRole(
                organization, "SYSTEM_ADMIN", "System Administrator"
        );

        OrganizationRole ordinaryRole = createRole(
                organization, "MEMBER", "Member"
        );

        setSystemRole(systemRole, true);
        roleRepository.saveAndFlush(systemRole);

        Page<OrganizationRole> result =
                roleRepository.findAllByOrganization_IdAndSystemRole(
                        organization.getId(),
                        true,
                        page(0, 20)
                );

        assertEquals(1, result.getTotalElements());
        assertEquals(systemRole.getId(), result.getContent().getFirst().getId());
    }
    @Test
    @DisplayName("Should filter ordinary roles")
    void test_11() {
        Organization organization = createOrganization("org-eleven");

        createRole(organization, "MEMBER", "Member");
        createRole(organization, "VIEWER", "Viewer");

        Page<OrganizationRole> result =
                roleRepository.findAllByOrganization_IdAndSystemRole(
                        organization.getId(),
                        false,
                        page(0, 20)
                );

        assertEquals(2, result.getTotalElements());
    }
    @Test
    @DisplayName("Should return empty page when organization has no roles")
    void test_12() {
        Organization organization = createOrganization("org-twelve");

        Page<OrganizationRole> result =
                roleRepository.findAllByOrganization_Id(
                        organization.getId(),
                        page(0, 20)
                );

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
    }
    @Test
    @DisplayName("Should return first page of roles")
    void test_13() {
        Organization organization = createOrganization("org-thirteen");

        createRole(organization, "ROLE_1", "Role 1");
        createRole(organization, "ROLE_2", "Role 2");
        createRole(organization, "ROLE_3", "Role 3");

        Page<OrganizationRole> result =
                roleRepository.findAllByOrganization_Id(
                        organization.getId(),
                        page(0, 2)
                );

        assertEquals(2, result.getContent().size());
        assertEquals(3, result.getTotalElements());
        assertTrue(result.hasNext());
    }
    @Test
    @DisplayName("Should return second page of roles")
    void test_14() {
        Organization organization = createOrganization("org-fourteen");

        createRole(organization, "ROLE_1", "Role 1");
        createRole(organization, "ROLE_2", "Role 2");
        createRole(organization, "ROLE_3", "Role 3");

        Page<OrganizationRole> result =
                roleRepository.findAllByOrganization_Id(
                        organization.getId(),
                        page(1, 2)
                );

        assertEquals(1, result.getContent().size());
        assertEquals(3, result.getTotalElements());
        assertFalse(result.hasNext());
    }
    @Test
    @DisplayName("Should return correct total number of roles")
    void test_15() {
        Organization organization = createOrganization("org-fifteen");

        createRole(organization, "ROLE_1", "Role 1");
        createRole(organization, "ROLE_2", "Role 2");
        createRole(organization, "ROLE_3", "Role 3");

        Page<OrganizationRole> result =
                roleRepository.findAllByOrganization_Id(
                        organization.getId(),
                        page(0, 2)
                );

        assertEquals(3, result.getTotalElements());
    }
    @Test
    @DisplayName("Should return empty page when requested page is out of range")
    void test_16() {
        Organization organization = createOrganization("org-sixteen");

        createRole(organization, "ADMIN", "Administrator");

        Page<OrganizationRole> result =
                roleRepository.findAllByOrganization_Id(
                        organization.getId(),
                        page(5, 2)
                );

        assertTrue(result.isEmpty());
        assertEquals(1, result.getTotalElements());
    }
    @Test
    @DisplayName("Should reject duplicate role code within same organization")
    void test_17() {
        Organization organization = createOrganization("org-seventeen");

        createRole(organization, "ADMIN", "Administrator");

        OrganizationRole duplicate = new OrganizationRole(
                organization,
                "ADMIN",
                "Another Administrator",
                null
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                roleRepository.saveAndFlush(duplicate)
        );
    }
    @Test
    @DisplayName("Should allow same role code in different organizations")
    void test_18() {
        Organization organizationOne = createOrganization("org-eighteen-a");
        Organization organizationTwo = createOrganization("org-eighteen-b");

        OrganizationRole roleOne = createRole(
                organizationOne, "ADMIN", "Administrator"
        );

        OrganizationRole roleTwo = createRole(
                organizationTwo, "ADMIN", "Administrator"
        );

        assertNotEquals(roleOne.getId(), roleTwo.getId());
    }
    @Test
    @DisplayName("Should allow different descriptions for different roles")
    void test_19() {
        Organization organization = createOrganization("org-nineteen");

        OrganizationRole roleOne = new OrganizationRole(
                organization, "ADMIN", "Administrator", "Full access"
        );

        OrganizationRole roleTwo = new OrganizationRole(
                organization, "VIEWER", "Viewer", "Read-only access"
        );

        roleRepository.saveAndFlush(roleOne);
        roleRepository.saveAndFlush(roleTwo);

        assertEquals("Full access", roleOne.getDescription());
        assertEquals("Read-only access", roleTwo.getDescription());
    }
    @Test
    @DisplayName("Should update role name and description")
    void test_20() {
        Organization organization = createOrganization("org-twenty");

        OrganizationRole role = createRole(
                organization, "ADMIN", "Administrator"
        );

        role.updateName("Organization Administrator");
        role.updateDescription("Updated description");

        roleRepository.saveAndFlush(role);

        OrganizationRole updated = roleRepository.findById(role.getId())
                .orElseThrow();

        assertEquals("Organization Administrator", updated.getName());
        assertEquals("Updated description", updated.getDescription());
    }

    private void setSystemRole(OrganizationRole role, boolean value) {
        try {
            var field = OrganizationRole.class.getDeclaredField("systemRole");
            field.setAccessible(true);
            field.set(role, value);
        } catch (ReflectiveOperationException exception) {
            throw new RuntimeException(exception);
        }
    }
}
