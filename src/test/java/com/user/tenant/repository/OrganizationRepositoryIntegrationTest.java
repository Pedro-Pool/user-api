
package com.user.tenant.repository;

import com.user.AbstractPostgresTest;
import com.user.tenant.entity.Organization;
import com.user.tenant.enums.OrganizationStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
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
class OrganizationRepositoryIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private OrganizationRepository organizationRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        organizationRepository.deleteAll();
        organizationRepository.flush();
    }

    private Organization createOrganization(String name, String slug) {
        return new Organization(name, slug);
    }

    private PageRequest firstPage(int size) {
        return PageRequest.of(
                0,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
                        .and(Sort.by(Sort.Direction.DESC, "id"))
        );
    }
    @Test
    @DisplayName("Should save an organization with generated ID")
    void test_01() {
        Organization organization = createOrganization("Acme", "acme");

        Organization saved = organizationRepository.saveAndFlush(organization);

        assertNotNull(saved.getId());
        assertEquals("Acme", saved.getName());
        assertEquals("acme", saved.getSlug());
    }

    @Test
    @DisplayName("Should find organization by ID")
    void test_02() {
        Organization saved = organizationRepository.saveAndFlush(
                createOrganization("Acme", "acme")
        );

        Optional<Organization> result =
                organizationRepository.findById(saved.getId());

        assertTrue(result.isPresent());
        assertEquals(saved.getId(), result.get().getId());
    }

    @Test
    @DisplayName("Should persist organization data correctly")
    void test_03() {
        Organization saved = organizationRepository.saveAndFlush(
                createOrganization("Acme Corporation", "acme")
        );

        entityManager.clear();

        Organization found = organizationRepository.findById(saved.getId())
                .orElseThrow();

        assertEquals("Acme Corporation", found.getName());
        assertEquals("acme", found.getSlug());
        assertEquals(OrganizationStatus.ACTIVE, found.getStatus());
        assertNotNull(found.getCreatedAt());
        assertNotNull(found.getUpdatedAt());
    }

    @Test
    @DisplayName("Should update organization name")
    void test_04() {
        Organization saved = organizationRepository.saveAndFlush(
                createOrganization("Acme", "acme")
        );

        saved.updateName("Acme Corporation");
        organizationRepository.flush();
        entityManager.clear();

        Organization found = organizationRepository.findById(saved.getId())
                .orElseThrow();

        assertEquals("Acme Corporation", found.getName());
    }
    @Test
    @DisplayName("Should find organization by existing slug")
    void test_05() {
        organizationRepository.saveAndFlush(
                createOrganization("Acme", "acme")
        );

        Optional<Organization> result =
                organizationRepository.findBySlug("acme");

        assertTrue(result.isPresent());
        assertEquals("Acme", result.get().getName());
    }

    @Test
    @DisplayName("Should return empty when slug does not exist")
    void test_06() {
        Optional<Organization> result =
                organizationRepository.findBySlug("unknown");

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("Should return true when slug exists")
    void test_07() {
        organizationRepository.saveAndFlush(
                createOrganization("Acme", "acme")
        );

        assertTrue(organizationRepository.existsBySlug("acme"));
    }

    @Test
    @DisplayName("Should return false when slug does not exist")
    void test_08() {
        assertFalse(organizationRepository.existsBySlug("unknown"));
    }
    @Test
    @DisplayName("Should reject duplicate organization slug")
    void test_09() {
        organizationRepository.saveAndFlush(
                createOrganization("Acme", "acme")
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> organizationRepository.saveAndFlush(
                        createOrganization("Another Acme", "acme")
                )
        );
    }

    @Test
    @DisplayName("Should allow organizations with different slugs")
    void test_10() {
        Organization first = organizationRepository.saveAndFlush(
                createOrganization("Acme", "acme")
        );

        Organization second = organizationRepository.saveAndFlush(
                createOrganization("Globex", "globex")
        );

        assertNotNull(first.getId());
        assertNotNull(second.getId());
        assertNotEquals(first.getId(), second.getId());
    }
    @Test
    @DisplayName("Should return only active organizations")
    void test_11() {
        organizationRepository.saveAndFlush(
                createOrganization("Acme", "acme")
        );

        Organization suspended = createOrganization("Globex", "globex");
        suspended.changeStatus(OrganizationStatus.SUSPENDED);
        organizationRepository.saveAndFlush(suspended);

        Page<Organization> result =
                organizationRepository.findAllByStatus(
                        OrganizationStatus.ACTIVE,
                        firstPage(20)
                );

        assertEquals(1, result.getTotalElements());
        assertEquals("acme", result.getContent().getFirst().getSlug());
    }

    @Test
    @DisplayName("Should return only suspended organizations")
    void test_12() {
        Organization active = createOrganization("Acme", "acme");
        organizationRepository.saveAndFlush(active);

        Organization suspended = createOrganization("Globex", "globex");
        suspended.changeStatus(OrganizationStatus.SUSPENDED);
        organizationRepository.saveAndFlush(suspended);

        Page<Organization> result =
                organizationRepository.findAllByStatus(
                        OrganizationStatus.SUSPENDED,
                        firstPage(20)
                );

        assertEquals(1, result.getTotalElements());
        assertEquals("globex", result.getContent().getFirst().getSlug());
    }

    @Test
    @DisplayName("Should return empty page when status has no organizations")
    void test_13() {
        Page<Organization> result =
                organizationRepository.findAllByStatus(
                        OrganizationStatus.DISABLED,
                        firstPage(20)
                );

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
    }
    @Test
    @DisplayName("Should return the first page of organizations")
    void test_14() {
        for (int i = 1; i <= 5; i++) {
            organizationRepository.saveAndFlush(
                    createOrganization("Organization " + i, "org-" + i)
            );
        }

        Page<Organization> result =
                organizationRepository.findAllBy(firstPage(2));

        assertEquals(2, result.getContent().size());
        assertEquals(5, result.getTotalElements());
        assertEquals(0, result.getNumber());
        assertTrue(result.hasNext());
    }

    @Test
    @DisplayName("Should return the second page of organizations")
    void test_15() {
        for (int i = 1; i <= 5; i++) {
            organizationRepository.saveAndFlush(
                    createOrganization("Organization " + i, "org-" + i)
            );
        }

        PageRequest secondPage = PageRequest.of(
                1,
                2,
                Sort.by(Sort.Direction.DESC, "createdAt")
                        .and(Sort.by(Sort.Direction.DESC, "id"))
        );

        Page<Organization> result =
                organizationRepository.findAllBy(secondPage);

        assertEquals(2, result.getContent().size());
        assertEquals(5, result.getTotalElements());
        assertEquals(1, result.getNumber());
        assertTrue(result.hasNext());
    }

    @Test
    @DisplayName("Should return correct total number of organizations")
    void test_16() {
        for (int i = 1; i <= 5; i++) {
            organizationRepository.saveAndFlush(
                    createOrganization("Organization " + i, "org-" + i)
            );
        }

        Page<Organization> result =
                organizationRepository.findAllBy(firstPage(2));

        assertEquals(5, result.getTotalElements());
    }

    @Test
    @DisplayName("Should return empty page when requested page is out of range")
    void test_17() {
        for (int i = 1; i <= 3; i++) {
            organizationRepository.saveAndFlush(
                    createOrganization("Organization " + i, "org-" + i)
            );
        }

        PageRequest outOfRange = PageRequest.of(
                5,
                2,
                Sort.by(Sort.Direction.DESC, "createdAt")
                        .and(Sort.by(Sort.Direction.DESC, "id"))
        );

        Page<Organization> result =
                organizationRepository.findAllBy(outOfRange);

        assertTrue(result.isEmpty());
        assertEquals(3, result.getTotalElements());
        assertEquals(5, result.getNumber());
    }
}
