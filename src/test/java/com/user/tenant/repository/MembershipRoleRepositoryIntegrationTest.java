package com.user.tenant.repository;

import com.user.AbstractPostgresTest;
import com.user.identity.entity.User;
import com.user.identity.repository.UserRepository;
import com.user.tenant.entity.MembershipRole;
import com.user.tenant.entity.MembershipRoleId;
import com.user.tenant.entity.Organization;
import com.user.tenant.entity.OrganizationMembership;
import com.user.tenant.entity.OrganizationRole;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class MembershipRoleRepositoryIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private MembershipRoleRepository membershipRoleRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    @Autowired
    private OrganizationRoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        membershipRoleRepository.deleteAll();
        membershipRepository.deleteAll();
        roleRepository.deleteAll();
        organizationRepository.deleteAll();
        userRepository.deleteAll();
    }

    private Organization createOrganization(String suffix) {
        return organizationRepository.saveAndFlush(
                new Organization(
                        "Organization " + suffix,
                        "organization-" + suffix
                )
        );
    }

    private User createUser(String suffix) {
        return userRepository.saveAndFlush(
                new User(
                        "Test User " + suffix,
                        "Test",
                        suffix
                )
        );
    }

    private OrganizationMembership createMembership(
            Organization organization,
            String suffix
    ) {
        User user = createUser(suffix);

        return membershipRepository.saveAndFlush(
                new OrganizationMembership(
                        organization,
                        user,
                        null
                )
        );
    }

    private OrganizationRole createRole(
            Organization organization,
            String code
    ) {
        return roleRepository.saveAndFlush(
                new OrganizationRole(
                        organization,
                        code,
                        code + " Role",
                        "Role description"
                )
        );
    }

    private MembershipRole createMembershipRole(
            OrganizationMembership membership,
            OrganizationRole role,
            User assignedBy,
            Instant expiresAt
    ) {
        return membershipRoleRepository.saveAndFlush(
                new MembershipRole(
                        membership,
                        role,
                        assignedBy,
                        expiresAt
                )
        );
    }

    @Test
    @DisplayName("Should save membership role")
    void test_01() {
        Organization organization = createOrganization("save");

        OrganizationMembership membership =
                createMembership(organization, "save");

        UUID organizationId = organization.getId();
        UUID membershipId = membership.getId();

        entityManager.flush();
        entityManager.clear();

        organization = organizationRepository.findById(organizationId)
                .orElseThrow();

        membership = membershipRepository.findById(membershipId)
                .orElseThrow();

        OrganizationRole role = createRole(organization, "ADMIN");

        assertThat(membership.getId()).isEqualTo(membershipId);

        createMembershipRole(membership, role, null, null);

        assertThat(membershipRoleRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should find membership role by composite ID")
    void test_02() {
        Organization organization = createOrganization("find-id");
        OrganizationMembership membership =
                createMembership(organization, "find-id");
        OrganizationRole role = createRole(organization, "ADMIN");

        createMembershipRole(membership, role, null, null);

        MembershipRoleId id = new MembershipRoleId(
                membership.getId(),
                role.getId()
        );

        assertThat(membershipRoleRepository.findById(id)).isPresent();
    }

    @Test
    @DisplayName("Should reload membership role from database")
    void test_03() {
        Organization organization = createOrganization("reload");
        OrganizationMembership membership =
                createMembership(organization, "reload");
        OrganizationRole role = createRole(organization, "ADMIN");

        createMembershipRole(membership, role, null, null);

        MembershipRoleId id = new MembershipRoleId(
                membership.getId(),
                role.getId()
        );

        entityManager.clear();

        MembershipRole found = membershipRoleRepository.findById(id)
                .orElseThrow();

        assertThat(found.getOrganizationMembership().getId())
                .isEqualTo(membership.getId());
        assertThat(found.getOrganizationRole().getId()).isEqualTo(role.getId());
        assertThat(found.getAssignedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should preserve organization relationship")
    void test_04() {
        Organization organization = createOrganization("organization");
        OrganizationMembership membership =
                createMembership(organization, "organization");
        OrganizationRole role = createRole(organization, "ADMIN");

        createMembershipRole(membership, role, null, null);

        MembershipRoleId id = new MembershipRoleId(
                membership.getId(),
                role.getId()
        );

        entityManager.clear();

        MembershipRole found = membershipRoleRepository.findById(id)
                .orElseThrow();

        assertThat(found.getOrganizationMembership().getOrganization().getId())
                .isEqualTo(organization.getId());

        assertThat(found.getOrganizationRole().getOrganization().getId())
                .isEqualTo(organization.getId());
    }

    @Test
    @DisplayName("Should preserve assigned by relationship")
    void test_05() {
        Organization organization = createOrganization("assigned-by");
        OrganizationMembership membership =
                createMembership(organization, "assigned-by");
        OrganizationRole role = createRole(organization, "ADMIN");
        User assignedBy = createUser("assigned-by-admin");

        createMembershipRole(membership, role, assignedBy, null);

        MembershipRoleId id = new MembershipRoleId(
                membership.getId(),
                role.getId()
        );

        entityManager.clear();

        MembershipRole found = membershipRoleRepository.findById(id)
                .orElseThrow();

        assertThat(found.getAssignedBy().getId())
                .isEqualTo(assignedBy.getId());
    }

    @Test
    @DisplayName("Should allow null assigned by")
    void test_06() {
        Organization organization = createOrganization("null-assigned");
        OrganizationMembership membership =
                createMembership(organization, "null-assigned");
        OrganizationRole role = createRole(organization, "ADMIN");

        createMembershipRole(membership, role, null, null);

        MembershipRoleId id = new MembershipRoleId(
                membership.getId(),
                role.getId()
        );

        entityManager.clear();

        MembershipRole found = membershipRoleRepository.findById(id)
                .orElseThrow();

        assertThat(found.getAssignedBy()).isNull();
    }

    @Test
    @DisplayName("Should allow null expiration")
    void test_07() {
        Organization organization = createOrganization("null-expiration");
        OrganizationMembership membership =
                createMembership(organization, "null-expiration");
        OrganizationRole role = createRole(organization, "ADMIN");

        createMembershipRole(membership, role, null, null);

        MembershipRoleId id = new MembershipRoleId(
                membership.getId(),
                role.getId()
        );

        assertThat(membershipRoleRepository.findById(id)
                .orElseThrow().getExpiresAt()).isNull();
    }

    @Test
    @DisplayName("Should persist future expiration")
    void test_08() {
        Organization organization = createOrganization("expiration");
        OrganizationMembership membership =
                createMembership(organization, "expiration");
        OrganizationRole role = createRole(organization, "ADMIN");

        Instant expiration = Instant.now().plusSeconds(3600);

        createMembershipRole(membership, role, null, expiration);

        MembershipRoleId id = new MembershipRoleId(
                membership.getId(),
                role.getId()
        );

        entityManager.clear();

        MembershipRole found = membershipRoleRepository.findById(id)
                .orElseThrow();

        assertThat(found.getExpiresAt())
                .isEqualTo(
                        expiration.plusNanos(500)
                                .truncatedTo(ChronoUnit.MICROS)
                );
    }

    @Test
    @DisplayName("Should find membership roles by membership ID")
    void test_09() {
        Organization organization = createOrganization("by-membership");
        OrganizationMembership membership =
                createMembership(organization, "by-membership");

        createMembershipRole(
                membership,
                createRole(organization, "ADMIN"),
                null,
                null
        );

        createMembershipRole(
                membership,
                createRole(organization, "EDITOR"),
                null,
                null
        );

        Page<MembershipRole> page =
                membershipRoleRepository.findAllByOrganizationMembership_Id(
                        membership.getId(),
                        PageRequest.of(0, 10)
                );

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should find membership roles by role ID")
    void test_10() {
        Organization organization = createOrganization("by-role");
        OrganizationRole role = createRole(organization, "ADMIN");

        OrganizationMembership first =
                createMembership(organization, "by-role-first");

        OrganizationMembership second =
                createMembership(organization, "by-role-second");

        createMembershipRole(first, role, null, null);
        createMembershipRole(second, role, null, null);

        Page<MembershipRole> page =
                membershipRoleRepository.findAllByOrganizationRole_Id(
                        role.getId(),
                        PageRequest.of(0, 10)
                );

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should find membership role by membership and role IDs")
    void test_11() {
        Organization organization = createOrganization("find-composite");
        OrganizationMembership membership =
                createMembership(organization, "find-composite");
        OrganizationRole role = createRole(organization, "ADMIN");

        createMembershipRole(membership, role, null, null);

        assertThat(
                membershipRoleRepository
                        .findByOrganizationMembership_IdAndOrganizationRole_Id(
                                membership.getId(),
                                role.getId()
                        )
        ).isPresent();
    }

    @Test
    @DisplayName("Should confirm membership role exists")
    void test_12() {
        Organization organization = createOrganization("exists");
        OrganizationMembership membership =
                createMembership(organization, "exists");
        OrganizationRole role = createRole(organization, "ADMIN");

        createMembershipRole(membership, role, null, null);

        assertThat(
                membershipRoleRepository.existsByOrganizationMembership_IdAndOrganizationRole_Id(
                        membership.getId(),
                        role.getId()
                )
        ).isTrue();
    }

    @Test
    @DisplayName("Should return false when membership role does not exist")
    void test_13() {
        assertThat(
                membershipRoleRepository.existsByOrganizationMembership_IdAndOrganizationRole_Id(
                        UUID.randomUUID(),
                        UUID.randomUUID()
                )
        ).isFalse();
    }

    @Test
    @DisplayName("Should find membership roles without expiration")
    void test_14() {
        Organization organization = createOrganization("without-expiration");
        OrganizationMembership membership =
                createMembership(organization, "without-expiration");

        OrganizationRole permanentRole =
                createRole(organization, "PERMANENT");

        OrganizationRole temporaryRole =
                createRole(organization, "TEMPORARY");

        createMembershipRole(
                membership,
                permanentRole,
                null,
                null
        );

        createMembershipRole(
                membership,
                temporaryRole,
                null,
                Instant.now().plusSeconds(3600)
        );

        Page<MembershipRole> page =
                membershipRoleRepository
                        .findAllByOrganizationMembership_IdAndExpiresAtIsNull(
                                membership.getId(),
                                PageRequest.of(0, 10)
                        );

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().getFirst().getOrganizationRole().getCode())
                .isEqualTo("PERMANENT");
    }

    @Test
    @DisplayName("Should isolate membership role queries by membership")
    void test_15() {
        Organization organization = createOrganization("isolation-membership");

        OrganizationMembership first =
                createMembership(organization, "isolation-first");

        OrganizationMembership second =
                createMembership(organization, "isolation-second");

        OrganizationRole role = createRole(organization, "ADMIN");

        createMembershipRole(first, role, null, null);

        Page<MembershipRole> page =
                membershipRoleRepository.findAllByOrganizationMembership_Id(
                        second.getId(),
                        PageRequest.of(0, 10)
                );

        assertThat(page.getContent()).isEmpty();
        assertThat(page.getTotalElements()).isZero();
    }

    @Test
    @DisplayName("Should isolate membership role queries by role")
    void test_16() {
        Organization organization = createOrganization("isolation-role");
        OrganizationMembership membership =
                createMembership(organization, "isolation-role");

        OrganizationRole firstRole = createRole(organization, "ADMIN");
        OrganizationRole secondRole = createRole(organization, "EDITOR");

        createMembershipRole(membership, firstRole, null, null);

        Page<MembershipRole> page =
                membershipRoleRepository.findAllByOrganizationMembership_Id(
                        secondRole.getId(),
                        PageRequest.of(0, 10)
                );

        assertThat(page.getContent()).isEmpty();
        assertThat(page.getTotalElements()).isZero();
    }

    @Test
    @DisplayName("Should return first page of membership roles")
    void test_17() {
        Organization organization = createOrganization("first-page");
        OrganizationMembership membership =
                createMembership(organization, "first-page");

        createMembershipRole(
                membership, createRole(organization, "ADMIN"), null, null
        );

        createMembershipRole(
                membership, createRole(organization, "EDITOR"), null, null
        );

        createMembershipRole(
                membership, createRole(organization, "VIEWER"), null, null
        );

        Page<MembershipRole> page =
                membershipRoleRepository.findAllByOrganizationMembership_Id(
                        membership.getId(),
                        PageRequest.of(0, 2)
                );

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getTotalPages()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should return second page of membership roles")
    void test_18() {
        Organization organization = createOrganization("second-page");
        OrganizationMembership membership =
                createMembership(organization, "second-page");

        createMembershipRole(
                membership, createRole(organization, "ADMIN"), null, null
        );

        createMembershipRole(
                membership, createRole(organization, "EDITOR"), null, null
        );

        createMembershipRole(
                membership, createRole(organization, "VIEWER"), null, null
        );

        Page<MembershipRole> page =
                membershipRoleRepository.findAllByOrganizationMembership_Id(
                        membership.getId(),
                        PageRequest.of(1, 2)
                );

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getTotalElements()).isEqualTo(3);
    }
}
