
package com.user.tenant.repository;

import com.user.AbstractPostgresTest;
import com.user.identity.entity.User;
import com.user.identity.repository.UserRepository;
import com.user.tenant.entity.Organization;
import com.user.tenant.entity.OrganizationMembership;
import com.user.tenant.enums.MembershipStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class OrganizationMembershipRepositoryIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        membershipRepository.deleteAll();
        organizationRepository.deleteAll();
        userRepository.deleteAll();
        membershipRepository.flush();
        organizationRepository.flush();
        userRepository.flush();
    }

    private Organization createOrganization(String name, String slug) {
        return organizationRepository.saveAndFlush(
                new Organization(name, slug)
        );
    }

    private User createUser(String name) {
        return userRepository.saveAndFlush(
                new User(name, name, "Silva")
        );
    }

    private OrganizationMembership createMembership(
            Organization organization,
            User user
    ) {
        return membershipRepository.saveAndFlush(
                new OrganizationMembership(organization, user, null)
        );
    }

    private PageRequest page(int number, int size) {
        return PageRequest.of(
                number,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
                        .and(Sort.by(Sort.Direction.DESC, "id"))
        );
    }

    private OrganizationMembership createMembershipWithStatus(
            Organization organization,
            User user,
            MembershipStatus status
    ) {
        OrganizationMembership membership =
                new OrganizationMembership(organization, user, null);

        switch (status) {
            case ACTIVE -> membership.acceptInvitation();
            case SUSPENDED -> {
                membership.acceptInvitation();
                membership.suspend();
            }
            case PENDING -> {

            }
            case REMOVED -> membership.remove();
        }

        return membershipRepository.saveAndFlush(membership);
    }

    @Test
    @DisplayName("Should save membership with generated ID and pending status")
    void test_01() {
        Organization organization = createOrganization("Acme", "acme");
        User user = createUser("Pedro");

        OrganizationMembership saved =
                createMembership(organization, user);

        assertNotNull(saved.getId());
        assertEquals(MembershipStatus.PENDING, saved.getStatus());
    }

    @Test
    @DisplayName("Should find membership by ID")
    void test_02() {
        Organization organization = createOrganization("Acme", "acme");
        User user = createUser("Pedro");

        OrganizationMembership saved =
                createMembership(organization, user);

        Optional<OrganizationMembership> result =
                membershipRepository.findById(saved.getId());

        assertTrue(result.isPresent());
        assertEquals(saved.getId(), result.get().getId());
    }

    @Test
    @DisplayName("Should persist organization and user relationships")
    void test_03() {
        Organization organization = createOrganization("Acme", "acme");
        User user = createUser("Pedro");

        OrganizationMembership saved =
                createMembership(organization, user);

        membershipRepository.flush();

        OrganizationMembership found =
                membershipRepository.findById(saved.getId()).orElseThrow();

        assertEquals(organization.getId(), found.getOrganization().getId());
        assertEquals(user.getId(), found.getUser().getId());
    }

    @Test
    @DisplayName("Should find membership by organization and user")
    void test_04() {
        Organization organization = createOrganization("Acme", "acme");
        User user = createUser("Pedro");

        createMembership(organization, user);

        Optional<OrganizationMembership> result =
                membershipRepository.findByOrganization_IdAndUser_Id(
                        organization.getId(),
                        user.getId()
                );

        assertTrue(result.isPresent());
    }
    @Test
    @DisplayName("Should return empty when membership does not exist")
    void test_05() {
        Organization organization = createOrganization("Acme", "acme");
        User user = createUser("Pedro");

        Optional<OrganizationMembership> result =
                membershipRepository.findByOrganization_IdAndUser_Id(
                        organization.getId(),
                        user.getId()
                );

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("Should return true when membership exists")
    void test_06() {
        Organization organization = createOrganization("Acme", "acme");
        User user = createUser("Pedro");

        createMembership(organization, user);

        assertTrue(
                membershipRepository.existsByOrganization_IdAndUser_Id(
                        organization.getId(),
                        user.getId()
                )
        );
    }

    @Test
    @DisplayName("Should return false when membership does not exist")
    void test_07() {
        Organization organization = createOrganization("Acme", "acme");
        User user = createUser("Pedro");

        assertFalse(
                membershipRepository.existsByOrganization_IdAndUser_Id(
                        organization.getId(),
                        user.getId()
                )
        );
    }

    // 3. Consultas por status

    @Test
    @DisplayName("Should return only active memberships")
    void test_08() {
        Organization organization = createOrganization("Acme", "acme");

        createMembershipWithStatus(
                organization, createUser("Pedro"), MembershipStatus.ACTIVE
        );

        createMembershipWithStatus(
                organization, createUser("Joao"), MembershipStatus.PENDING
        );

        Page<OrganizationMembership> result =
                membershipRepository.findAllByOrganization_IdAndStatus(
                        organization.getId(),
                        MembershipStatus.ACTIVE,
                        page(0, 20)
                );

        assertEquals(1, result.getTotalElements());
        assertEquals(MembershipStatus.ACTIVE, result.getContent().getFirst().getStatus());
    }

    @Test
    @DisplayName("Should return only pending memberships")
    void test_09() {
        Organization organization = createOrganization("Acme", "acme");

        createMembershipWithStatus(
                organization, createUser("Pedro"), MembershipStatus.PENDING
        );

        createMembershipWithStatus(
                organization, createUser("Joao"), MembershipStatus.ACTIVE
        );

        Page<OrganizationMembership> result =
                membershipRepository.findAllByOrganization_IdAndStatus(
                        organization.getId(),
                        MembershipStatus.PENDING,
                        page(0, 20)
                );

        assertEquals(1, result.getTotalElements());
        assertEquals(MembershipStatus.PENDING, result.getContent().getFirst().getStatus());
    }

    @Test
    @DisplayName("Should return only suspended memberships")
    void test_10() {
        Organization organization = createOrganization("Acme", "acme");

        createMembershipWithStatus(
                organization, createUser("Pedro"), MembershipStatus.SUSPENDED
        );

        createMembershipWithStatus(
                organization, createUser("Joao"), MembershipStatus.ACTIVE
        );

        Page<OrganizationMembership> result =
                membershipRepository.findAllByOrganization_IdAndStatus(
                        organization.getId(),
                        MembershipStatus.SUSPENDED,
                        page(0, 20)
                );

        assertEquals(1, result.getTotalElements());
        assertEquals(MembershipStatus.SUSPENDED, result.getContent().getFirst().getStatus());
    }

    @Test
    @DisplayName("Should return empty page when status has no memberships")
    void test_11() {
        Organization organization = createOrganization("Acme", "acme");

        Page<OrganizationMembership> result =
                membershipRepository.findAllByOrganization_IdAndStatus(
                        organization.getId(),
                        MembershipStatus.REMOVED,
                        page(0, 20)
                );

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
    }
    @Test
    @DisplayName("Should return only memberships belonging to the requested user")
    void test_12() {
        Organization organization1 = createOrganization("Acme", "acme");
        Organization organization2 = createOrganization("Globex", "globex");

        User user = createUser("Pedro");
        User anotherUser = createUser("Joao");

        createMembership(organization1, user);
        createMembership(organization2, user);
        createMembership(organization1, anotherUser);

        Page<OrganizationMembership> result =
                membershipRepository.findAllByUser_Id(
                        user.getId(),
                        page(0, 20)
                );

        assertEquals(2, result.getTotalElements());
        assertTrue(result.getContent().stream()
                .allMatch(m -> m.getUser().getId().equals(user.getId())));
    }

    @Test
    @DisplayName("Should return only memberships belonging to the requested organization")
    void test_13() {
        Organization organization1 = createOrganization("Acme", "acme");
        Organization organization2 = createOrganization("Globex", "globex");

        createMembership(organization1, createUser("Pedro"));
        createMembership(organization1, createUser("Joao"));
        createMembership(organization2, createUser("Maria"));

        Page<OrganizationMembership> result =
                membershipRepository.findAllByOrganization_Id(
                        organization1.getId(),
                        page(0, 20)
                );

        assertEquals(2, result.getTotalElements());
        assertTrue(result.getContent().stream()
                .allMatch(m -> m.getOrganization().getId().equals(organization1.getId())));
    }

    @Test
    @DisplayName("Should return the first page of organization memberships")
    void test_14() {
        Organization organization = createOrganization("Acme", "acme");

        for (int i = 1; i <= 5; i++) {
            createMembership(organization, createUser("User" + i));
        }

        Page<OrganizationMembership> result =
                membershipRepository.findAllByOrganization_Id(
                        organization.getId(),
                        page(0, 2)
                );

        assertEquals(2, result.getNumberOfElements());
        assertEquals(5, result.getTotalElements());
        assertTrue(result.hasNext());
    }

    @Test
    @DisplayName("Should return the second page of organization memberships")
    void test_15() {
        Organization organization = createOrganization("Acme", "acme");

        for (int i = 1; i <= 5; i++) {
            createMembership(organization, createUser("User" + i));
        }

        Page<OrganizationMembership> result =
                membershipRepository.findAllByOrganization_Id(
                        organization.getId(),
                        page(1, 2)
                );

        assertEquals(2, result.getNumberOfElements());
        assertEquals(1, result.getNumber());
        assertEquals(5, result.getTotalElements());
    }

    @Test
    @DisplayName("Should return the first page of user memberships")
    void test_16() {
        Organization organization1 = createOrganization("Acme", "acme");
        Organization organization2 = createOrganization("Globex", "globex");
        Organization organization3 = createOrganization("Initech", "initech");

        User user = createUser("Pedro");

        createMembership(organization1, user);
        createMembership(organization2, user);
        createMembership(organization3, user);

        Page<OrganizationMembership> result =
                membershipRepository.findAllByUser_Id(
                        user.getId(),
                        page(0, 2)
                );

        assertEquals(2, result.getNumberOfElements());
        assertEquals(3, result.getTotalElements());
        assertTrue(result.hasNext());
    }

    @Test
    @DisplayName("Should return the correct total number of memberships")
    void test_17() {
        Organization organization = createOrganization("Acme", "acme");

        for (int i = 1; i <= 5; i++) {
            createMembership(organization, createUser("User" + i));
        }

        Page<OrganizationMembership> result =
                membershipRepository.findAllByOrganization_Id(
                        organization.getId(),
                        page(0, 2)
                );

        assertEquals(5, result.getTotalElements());
    }

    @Test
    @DisplayName("Should return empty page when requested page is out of range")
    void test_18() {
        Organization organization = createOrganization("Acme", "acme");

        for (int i = 1; i <= 3; i++) {
            createMembership(organization, createUser("User" + i));
        }

        Page<OrganizationMembership> result =
                membershipRepository.findAllByOrganization_Id(
                        organization.getId(),
                        page(5, 2)
                );

        assertTrue(result.isEmpty());
        assertEquals(3, result.getTotalElements());
        assertEquals(5, result.getNumber());
    }
    @Test
    @DisplayName("Should reject duplicate membership for the same organization and user")
    void test_19() {
        Organization organization = createOrganization("Acme", "acme");
        User user = createUser("Pedro");

        createMembership(organization, user);

        assertThrows(
                DataIntegrityViolationException.class,
                () -> membershipRepository.saveAndFlush(
                        new OrganizationMembership(organization, user, null)
                )
        );
    }

    @Test
    @DisplayName("Should allow the same user in different organizations")
    void test_20() {
        Organization organization1 = createOrganization("Acme", "acme");
        Organization organization2 = createOrganization("Globex", "globex");

        User user = createUser("Pedro");

        OrganizationMembership first =
                createMembership(organization1, user);

        OrganizationMembership second =
                createMembership(organization2, user);

        assertNotNull(first.getId());
        assertNotNull(second.getId());
        assertNotEquals(first.getId(), second.getId());

        assertEquals(
                2,
                membershipRepository.findAllByUser_Id(
                        user.getId(),
                        page(0, 20)
                ).getTotalElements()
        );
    }
}
