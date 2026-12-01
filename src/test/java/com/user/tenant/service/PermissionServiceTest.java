package com.user.tenant.service;

import com.user.tenant.entity.Permission;
import com.user.tenant.exception.PermissionAlreadyExistsException;
import com.user.tenant.exception.PermissionNotFoundException;
import com.user.tenant.repository.PermissionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PermissionServiceTest {

    @Mock
    private PermissionRepository permissionRepository;

    @InjectMocks
    private PermissionService permissionService;

    @Test
    @DisplayName("Should create a permission")
    void test_01() {
        Permission permission = new Permission(
                "USER",
                "READ",
                "Read users"
        );

        when(permissionRepository.existsByCode("USER.READ"))
                .thenReturn(false);

        when(permissionRepository.existsByResourceAndAction("USER", "READ"))
                .thenReturn(false);

        when(permissionRepository.save(any(Permission.class)))
                .thenReturn(permission);

        Permission result = permissionService.create(
                "USER",
                "READ",
                "Read users"
        );

        assertThat(result).isNotNull();
        assertThat(result.getCode()).isEqualTo("USER.READ");
        assertThat(result.getResource()).isEqualTo("USER");
        assertThat(result.getAction()).isEqualTo("READ");

        verify(permissionRepository).save(any(Permission.class));
    }

    @Test
    @DisplayName("Should not create a permission with duplicate code")
    void test_02() {
        when(permissionRepository.existsByCode("USER.READ"))
                .thenReturn(true);

        assertThatThrownBy(() -> permissionService.create(
                "USER",
                "READ",
                "Read users"
        ))
                .isInstanceOf(PermissionAlreadyExistsException.class);

        verify(permissionRepository, never()).save(any(Permission.class));
        verify(permissionRepository, never())
                .existsByResourceAndAction(anyString(), anyString());
    }

    @Test
    @DisplayName("Should not create a permission with duplicate resource and action values.")
    void test_03() {
        when(permissionRepository.existsByCode("USER.READ"))
                .thenReturn(false);

        when(permissionRepository.existsByResourceAndAction("USER", "READ"))
                .thenReturn(true);

        assertThatThrownBy(() -> permissionService.create(
                "USER",
                "READ",
                "Read users"
        ))
                .isInstanceOf(PermissionAlreadyExistsException.class);

        verify(permissionRepository, never()).save(any(Permission.class));
    }

    @Test
    @DisplayName("Should normalize permission values before checking duplicates")
    void test_04() {
        Permission permission = new Permission(
                "USER",
                "READ",
                "Read users"
        );

        when(permissionRepository.existsByCode("USER.READ"))
                .thenReturn(false);

        when(permissionRepository.existsByResourceAndAction("USER", "READ"))
                .thenReturn(false);

        when(permissionRepository.save(any(Permission.class)))
                .thenReturn(permission);

        Permission result = permissionService.create(
                " user ",
                " read ",
                "Read users"
        );

        assertThat(result.getCode()).isEqualTo("USER.READ");
        assertThat(result.getResource()).isEqualTo("USER");
        assertThat(result.getAction()).isEqualTo("READ");

        verify(permissionRepository).existsByCode("USER.READ");
        verify(permissionRepository).existsByResourceAndAction("USER", "READ");
        verify(permissionRepository).save(any(Permission.class));
    }

    @Test
    @DisplayName("Should find permission by ID")
    void test_05() {
        UUID permissionId = UUID.randomUUID();

        Permission permission = mock(Permission.class);

        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.of(permission));

        Permission result = permissionService.findById(permissionId);

        assertThat(result).isEqualTo(permission);
    }

    @Test
    @DisplayName("Should throw exception when permission ID does not exist")
    void test_06() {
        UUID permissionId = UUID.randomUUID();

        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> permissionService.findById(permissionId))
                .isInstanceOf(PermissionNotFoundException.class);
    }

    @Test
    @DisplayName("Should find permission by code")
    void test_07() {
        Permission permission = new Permission(
                "USER",
                "READ",
                "Read users"
        );

        when(permissionRepository.findByCode("USER.READ"))
                .thenReturn(Optional.of(permission));

        Permission result = permissionService.findByCode(" user.read ");

        assertThat(result).isEqualTo(permission);

        verify(permissionRepository).findByCode("USER.READ");
    }

    @Test
    @DisplayName("Should throw exception when permission code does not exist")
    void test_08() {
        when(permissionRepository.findByCode("USER.READ"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> permissionService.findByCode("USER.READ"))
                .isInstanceOf(PermissionNotFoundException.class);
    }

    @Test
    @DisplayName("Should find permission by resource and action")
    void test_09() {
        Permission permission = new Permission(
                "USER",
                "READ",
                "Read users"
        );

        when(permissionRepository.findByResourceAndAction("USER", "READ"))
                .thenReturn(Optional.of(permission));

        Permission result = permissionService.findByResourceAndAction(
                " user ",
                " read "
        );

        assertThat(result).isEqualTo(permission);
    }

    @Test
    @DisplayName("Should throw exception when resource and action do not exist")
    void test_10() {
        when(permissionRepository.findByResourceAndAction("USER", "READ"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                permissionService.findByResourceAndAction("USER", "READ")
        ).isInstanceOf(PermissionNotFoundException.class);
    }

    @Test
    @DisplayName("Should return paginated permissions")
    void test_11() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Permission> expectedPage = new PageImpl<>(List.of(
                new Permission("USER", "READ", "Read users")
        ));

        when(permissionRepository.findAll(pageable))
                .thenReturn(expectedPage);

        Page<Permission> result = permissionService.findAll(pageable);

        assertThat(result).isEqualTo(expectedPage);
        assertThat(result.getContent()).hasSize(1);
    }
    @Test
    @DisplayName("Should update permission description")
    void test_12() {
        UUID permissionId = UUID.randomUUID();

        Permission permission = spy(new Permission(
                "USER",
                "READ",
                "Old description"
        ));

        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.of(permission));

        when(permissionRepository.save(permission))
                .thenReturn(permission);

        Permission result = permissionService.updateDescription(
                permissionId,
                "New description"
        );

        assertThat(result.getDescription()).isEqualTo("New description");
        assertThat(result.getCode()).isEqualTo("USER.READ");

        verify(permissionRepository).save(permission);
    }
    @Test
    @DisplayName("Should throw exception when updating nonexistent permission")
    void test_13() {
        UUID permissionId = UUID.randomUUID();

        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                permissionService.updateDescription(permissionId, "New description")
        ).isInstanceOf(PermissionNotFoundException.class);

        verify(permissionRepository, never()).save(any(Permission.class));
    }
    @Test
    @DisplayName("Should reject invalid resource")
    void test_14() {
        assertThatThrownBy(() ->
                permissionService.create(null, "READ", null)
        ).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Should reject invalid action")
    void test_15() {
        assertThatThrownBy(() ->
                permissionService.create("USER", " ", null)
        ).isInstanceOf(IllegalArgumentException.class);
    }
    @Test
    @DisplayName("Should reject null permission ID")
    void test_16() {
        assertThatThrownBy(() ->
                permissionService.findById(null)
        ).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Should reject null pageable")
    void test_17() {
        assertThatThrownBy(() ->
                permissionService.findAll(null)
        ).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Should reject null permission code")
    void test_18() {
        assertThatThrownBy(() ->
                permissionService.findByCode(null)
        ).isInstanceOf(IllegalArgumentException.class);
    }
}