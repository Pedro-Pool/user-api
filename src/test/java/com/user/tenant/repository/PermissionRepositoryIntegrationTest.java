package com.user.tenant.repository;

import com.user.AbstractPostgresTest;
import com.user.tenant.entity.Permission;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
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
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
class PermissionRepositoryIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        permissionRepository.deleteAll();
        permissionRepository.flush();
    }

    private Permission createPermission(
            String code,
            String resource,
            String action,
            String description
    ) {
        return new Permission(code, resource, action, description);
    }

    @Test
    @DisplayName("Should save permission and generate UUID")
    void test_01() {
        Permission permission = createPermission(
                "USER_READ", "USER", "READ", "Read users"
        );

        Permission saved = permissionRepository.saveAndFlush(permission);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getId()).isInstanceOf(UUID.class);
    }

    @Test
    @DisplayName("Should find permission by ID")
    void test_02() {
        Permission saved = permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", "Read users")
        );

        Permission found = permissionRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(found.getId()).isEqualTo(saved.getId());
        assertThat(found.getCode()).isEqualTo("USER_READ");
    }

    @Test
    @DisplayName("Should reload permission data from database")
    void test_03() {
        Permission saved = permissionRepository.saveAndFlush(
                createPermission("USER_CREATE", "USER", "CREATE", "Create users")
        );

        UUID permissionId = saved.getId();

        entityManager.clear();

        Permission found = permissionRepository.findById(permissionId)
                .orElseThrow();

        assertThat(found.getCode()).isEqualTo("USER_CREATE");
        assertThat(found.getResource()).isEqualTo("USER");
        assertThat(found.getAction()).isEqualTo("CREATE");
        assertThat(found.getDescription()).isEqualTo("Create users");
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should find permission by code")
    void test_04() {
        permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", "Read users")
        );

        Permission found = permissionRepository.findByCode("USER_READ")
                .orElseThrow();

        assertThat(found.getResource()).isEqualTo("USER");
        assertThat(found.getAction()).isEqualTo("READ");
    }

    @Test
    @DisplayName("Should return empty when code does not exist")
    void test_05() {
        assertThat(permissionRepository.findByCode("UNKNOWN"))
                .isEmpty();
    }

    @Test
    @DisplayName("Should confirm permission exists by code")
    void test_06() {
        permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", "Read users")
        );

        assertThat(permissionRepository.existsByCode("USER_READ"))
                .isTrue();
    }

    @Test
    @DisplayName("Should return false when code does not exist")
    void test_07() {
        assertThat(permissionRepository.existsByCode("UNKNOWN"))
                .isFalse();
    }

    @Test
    @DisplayName("Should find permission by resource and action")
    void test_08() {
        permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", "Read users")
        );

        Permission found = permissionRepository
                .findByResourceAndAction("USER", "READ")
                .orElseThrow();

        assertThat(found.getCode()).isEqualTo("USER_READ");
    }

    @Test
    @DisplayName("Should return empty when resource and action do not exist")
    void test_09() {
        assertThat(permissionRepository
                .findByResourceAndAction("UNKNOWN", "READ"))
                .isEmpty();
    }

    @Test
    @DisplayName("Should confirm permission exists by resource and action")
    void test_10() {
        permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", "Read users")
        );

        assertThat(permissionRepository
                .existsByResourceAndAction("USER", "READ"))
                .isTrue();
    }

    @Test
    @DisplayName("Should return false when resource and action do not exist")
    void test_11() {
        assertThat(permissionRepository
                .existsByResourceAndAction("UNKNOWN", "READ"))
                .isFalse();
    }

    @Test
    @DisplayName("Should reject duplicate permission code")
    void test_12() {
        permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", "Read users")
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                permissionRepository.saveAndFlush(
                        createPermission(
                                "USER_READ", "PROFILE", "VIEW", "View profiles"
                        )
                )
        );
    }

    @Test
    @DisplayName("Should reject duplicate resource and action combination")
    void test_13() {
        permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", "Read users")
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                permissionRepository.saveAndFlush(
                        createPermission(
                                "ANOTHER_USER_READ",
                                "USER",
                                "READ",
                                "Another read permission"
                        )
                )
        );
    }

    @Test
    @DisplayName("Should allow same resource with different actions")
    void test_14() {
        permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", "Read users")
        );

        Permission saved = permissionRepository.saveAndFlush(
                createPermission("USER_CREATE", "USER", "CREATE", "Create users")
        );

        assertThat(saved.getId()).isNotNull();
        assertThat(permissionRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should allow different resources with same action")
    void test_15() {
        permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", "Read users")
        );

        Permission saved = permissionRepository.saveAndFlush(
                createPermission("PROFILE_READ", "PROFILE", "READ", "Read profiles")
        );

        assertThat(saved.getId()).isNotNull();
        assertThat(permissionRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should allow different resource and action combinations")
    void test_16() {
        permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", "Read users")
        );

        permissionRepository.saveAndFlush(
                createPermission("PROFILE_UPDATE", "PROFILE", "UPDATE", "Update profiles")
        );

        permissionRepository.saveAndFlush(
                createPermission("ORGANIZATION_DELETE", "ORGANIZATION", "DELETE", "Delete organizations")
        );

        assertThat(permissionRepository.count()).isEqualTo(3);
    }

    @Test
    @DisplayName("Should allow null description")
    void test_17() {
        Permission saved = permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", null)
        );

        entityManager.clear();

        Permission found = permissionRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(found.getDescription()).isNull();
    }

    @Test
    @DisplayName("Should return first page of permissions")
    void test_18() {
        permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", null)
        );
        permissionRepository.saveAndFlush(
                createPermission("USER_CREATE", "USER", "CREATE", null)
        );
        permissionRepository.saveAndFlush(
                createPermission("PROFILE_READ", "PROFILE", "READ", null)
        );

        Page<Permission> page = permissionRepository.findAll(
                PageRequest.of(0, 2, Sort.by("code").ascending())
        );

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getContent())
                .extracting(Permission::getCode)
                .containsExactly("PROFILE_READ", "USER_CREATE");
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getTotalPages()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should return second page of permissions")
    void test_19() {
        permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", null)
        );
        permissionRepository.saveAndFlush(
                createPermission("USER_CREATE", "USER", "CREATE", null)
        );
        permissionRepository.saveAndFlush(
                createPermission("PROFILE_READ", "PROFILE", "READ", null)
        );

        Page<Permission> page = permissionRepository.findAll(
                PageRequest.of(1, 2, Sort.by("code").ascending())
        );

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().getFirst().getCode())
                .isEqualTo("USER_READ");
        assertThat(page.getTotalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("Should return empty page when requested page is out of range")
    void test_20() {
        permissionRepository.saveAndFlush(
                createPermission("USER_READ", "USER", "READ", null)
        );

        Page<Permission> page = permissionRepository.findAll(
                PageRequest.of(5, 10)
        );

        assertThat(page.getContent()).isEmpty();
        assertThat(page.getTotalElements()).isEqualTo(1);
    }
}
