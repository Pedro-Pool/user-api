
package com.user.tenant.service;

import com.user.identity.entity.User;
import com.user.tenant.entity.*;
import com.user.tenant.exception.*;
import com.user.tenant.repository.*;
import org.junit.jupiter.api.BeforeEach;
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
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RolePermissionServiceTest {

    @Mock
    private RolePermissionRepository rolePermissionRepository;

    @Mock
    private OrganizationRoleRepository roleRepository;

    @Mock
    private PermissionRepository permissionRepository;

    @Mock
    private OrganizationRole role;

    @Mock
    private Permission permission;

    @Mock
    private Organization organization;

    @Mock
    private Organization anotherOrganization;

    @Mock
    private User assignedBy;

    @InjectMocks
    private RolePermissionService rolePermissionService;

    private UUID organizationId;
    private UUID anotherOrganizationId;
    private UUID roleId;
    private UUID permissionId;

    @BeforeEach
    void setUp() {
        organizationId = UUID.randomUUID();
        anotherOrganizationId = UUID.randomUUID();
        roleId = UUID.randomUUID();
        permissionId = UUID.randomUUID();
    }


    @Test
    @DisplayName("Should assign permission to organization role")
    void test_01() {
        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.of(permission));

        when(role.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(organizationId);
        when(role.getId()).thenReturn(roleId);
        when(permission.getId()).thenReturn(permissionId);

        when(rolePermissionRepository
                .existsByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                        organizationId, roleId, permissionId))
                .thenReturn(false);

        when(rolePermissionRepository.save(any(RolePermission.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RolePermission result = rolePermissionService.assignPermission(
                organizationId, roleId, permissionId, assignedBy
        );

        assertThat(result).isNotNull();
        assertThat(result.getId().getRoleId()).isEqualTo(roleId);
        assertThat(result.getId().getPermissionId()).isEqualTo(permissionId);
        assertThat(result.getOrganization()).isSameAs(organization);
        assertThat(result.getAssignedBy()).isSameAs(assignedBy);

        verify(rolePermissionRepository).save(any(RolePermission.class));
    }

    @Test
    @DisplayName("Should assign permission preserving assigned by user")
    void test_02() {
        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.of(permission));

        when(role.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(organizationId);
        when(role.getId()).thenReturn(roleId);
        when(permission.getId()).thenReturn(permissionId);

        when(rolePermissionRepository
                .existsByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                        organizationId, roleId, permissionId))
                .thenReturn(false);

        when(rolePermissionRepository.save(any(RolePermission.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RolePermission result = rolePermissionService.assignPermission(
                organizationId, roleId, permissionId, assignedBy
        );

        assertThat(result.getAssignedBy()).isSameAs(assignedBy);
    }

    @Test
    @DisplayName("Should reject duplicate permission assignment")
    void test_03() {
        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.of(permission));

        when(role.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(organizationId);

        when(rolePermissionRepository
                .existsByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                        organizationId, roleId, permissionId))
                .thenReturn(true);

        assertThatThrownBy(() ->
                rolePermissionService.assignPermission(
                        organizationId, roleId, permissionId, assignedBy
                )
        ).isInstanceOf(RolePermissionAlreadyExistsException.class);

        verify(rolePermissionRepository, never())
                .save(any(RolePermission.class));
    }

    @Test
    @DisplayName("Should reject assignment when organization role does not exist")
    void test_04() {
        when(roleRepository.findById(roleId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                rolePermissionService.assignPermission(
                        organizationId, roleId, permissionId, assignedBy
                )
        ).isInstanceOf(OrganizationRoleNotFoundException.class);

        verifyNoInteractions(permissionRepository);
        verify(rolePermissionRepository, never())
                .save(any(RolePermission.class));
    }

    @Test
    @DisplayName("Should reject assignment when permission does not exist")
    void test_05() {
        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                rolePermissionService.assignPermission(
                        organizationId, roleId, permissionId, assignedBy
                )
        ).isInstanceOf(PermissionNotFoundException.class);

        verify(rolePermissionRepository, never())
                .save(any(RolePermission.class));
    }

    @Test
    @DisplayName("Should reject assignment to a different organization")
    void test_06() {
        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.of(permission));

        when(role.getOrganization()).thenReturn(anotherOrganization);
        when(anotherOrganization.getId()).thenReturn(anotherOrganizationId);

        assertThatThrownBy(() ->
                rolePermissionService.assignPermission(
                        organizationId, roleId, permissionId, assignedBy
                )
        ).isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(rolePermissionRepository);
    }

    @Test
    @DisplayName("Should reject null organization ID")
    void test_07() {
        assertThatThrownBy(() ->
                rolePermissionService.assignPermission(
                        null, roleId, permissionId, assignedBy
                )
        ).isInstanceOf(NullPointerException.class);

        verifyNoInteractions(roleRepository, permissionRepository, rolePermissionRepository);
    }

    @Test
    @DisplayName("Should reject null role ID")
    void test_08() {
        assertThatThrownBy(() ->
                rolePermissionService.assignPermission(
                        organizationId, null, permissionId, assignedBy
                )
        ).isInstanceOf(NullPointerException.class);

        verifyNoInteractions(roleRepository, permissionRepository, rolePermissionRepository);
    }

    @Test
    @DisplayName("Should reject null permission ID")
    void test_09() {
        assertThatThrownBy(() ->
                rolePermissionService.assignPermission(
                        organizationId, roleId, null, assignedBy
                )
        ).isInstanceOf(NullPointerException.class);

        verifyNoInteractions(roleRepository, permissionRepository, rolePermissionRepository);
    }

    @Test
    @DisplayName("Should reject role whose organization has no ID")
    void test_10() {
        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.of(permission));

        when(role.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(null);

        assertThatThrownBy(() ->
                rolePermissionService.assignPermission(
                        organizationId, roleId, permissionId, assignedBy
                )
        ).isInstanceOf(NullPointerException.class);

        verifyNoInteractions(rolePermissionRepository);
    }

    @Test
    @DisplayName("Should reject role without organization")
    void test_11() {
        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.of(permission));

        when(role.getOrganization()).thenReturn(null);

        assertThatThrownBy(() ->
                rolePermissionService.assignPermission(
                        organizationId, roleId, permissionId, assignedBy
                )
        ).isInstanceOf(NullPointerException.class);

        verifyNoInteractions(rolePermissionRepository);
    }

    @Test
    @DisplayName("Should allow permission assignment without assigned by user")
    void test_12() {
        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.of(permission));

        when(role.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(organizationId);
        when(role.getId()).thenReturn(roleId);
        when(permission.getId()).thenReturn(permissionId);

        when(rolePermissionRepository
                .existsByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                        organizationId, roleId, permissionId))
                .thenReturn(false);

        when(rolePermissionRepository.save(any(RolePermission.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RolePermission result = rolePermissionService.assignPermission(
                organizationId, roleId, permissionId, null
        );

        assertThat(result).isNotNull();
        assertThat(result.getAssignedBy()).isNull();

        verify(rolePermissionRepository).save(any(RolePermission.class));
    }
    @Test
    @DisplayName("Should find role permission by composite ID")
    void test_13() {
        RolePermissionId id = new RolePermissionId(roleId, permissionId);
        RolePermission expected = mock(RolePermission.class);

        when(rolePermissionRepository.findById(id)).thenReturn(Optional.of(expected));

        RolePermission result = rolePermissionService.findById(id);

        assertThat(result).isSameAs(expected);

        verify(rolePermissionRepository).findById(id);
    }
    @Test
    @DisplayName("Should throw exception when role permission is not found by ID")
    void test_14() {
        RolePermissionId id = new RolePermissionId(roleId, permissionId);

        when(rolePermissionRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> rolePermissionService.findById(id))
                .isInstanceOf(RolePermissionNotFoundException.class);

        verify(rolePermissionRepository).findById(id);
    }
    @Test
    @DisplayName("Should find role permission by organization, role and permission")
    void test_15() {
        RolePermission expected = mock(RolePermission.class);

        when(rolePermissionRepository
                .findByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                        organizationId, roleId, permissionId))
                .thenReturn(Optional.of(expected));

        RolePermission result = rolePermissionService.findByOrganizationAndRoleAndPermission(
                organizationId, roleId, permissionId);

        assertThat(result).isSameAs(expected);

        verify(rolePermissionRepository)
                .findByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                        organizationId, roleId, permissionId);
    }
    @Test
    @DisplayName("Should throw exception when role permission is not found by organization, role and permission")
    void test_16() {
        when(rolePermissionRepository
                .findByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                        organizationId, roleId, permissionId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> rolePermissionService.findByOrganizationAndRoleAndPermission(
                organizationId, roleId, permissionId))
                .isInstanceOf(RolePermissionNotFoundException.class);

        verify(rolePermissionRepository)
                .findByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                        organizationId, roleId, permissionId);
    }
    @Test
    @DisplayName("Should list permissions by organization and role")
    void test_17() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<RolePermission> expected = new PageImpl<>(List.of(
                mock(RolePermission.class),
                mock(RolePermission.class)
        ));

        when(rolePermissionRepository
                .findAllByOrganization_IdAndOrganizationRole_Id(
                        organizationId, roleId, pageable))
                .thenReturn(expected);

        Page<RolePermission> result =
                rolePermissionService.findAllByOrganizationAndRole(
                        organizationId, roleId, pageable);

        assertThat(result).isSameAs(expected);
        assertThat(result.getContent()).hasSize(2);

        verify(rolePermissionRepository)
                .findAllByOrganization_IdAndOrganizationRole_Id(
                        organizationId, roleId, pageable);
    }
    @Test
    @DisplayName("Should list all role permissions by organization")
    void test_18() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<RolePermission> expected = new PageImpl<>(List.of(
                mock(RolePermission.class),
                mock(RolePermission.class)
        ));

        when(rolePermissionRepository
                .findAllByOrganization_Id(organizationId, pageable))
                .thenReturn(expected);

        Page<RolePermission> result =
                rolePermissionService.findAllByOrganization(organizationId, pageable);

        assertThat(result).isSameAs(expected);
        assertThat(result.getContent()).hasSize(2);

        verify(rolePermissionRepository)
                .findAllByOrganization_Id(organizationId, pageable);
    }
    @Test
    @DisplayName("Should revoke permission from role")
    void test_19() {
        RolePermission expected = mock(RolePermission.class);

        when(rolePermissionRepository
                .findByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                        organizationId, roleId, permissionId))
                .thenReturn(Optional.of(expected));

        rolePermissionService.revokePermission(
                organizationId, roleId, permissionId);

        verify(rolePermissionRepository)
                .findByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                        organizationId, roleId, permissionId);

        verify(rolePermissionRepository).delete(expected);
    }
    @Test
    @DisplayName("Should throw exception when revoking a non-existent role permission")
    void test_20() {
        when(rolePermissionRepository
                .findByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                        organizationId, roleId, permissionId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> rolePermissionService.revokePermission(
                organizationId, roleId, permissionId))
                .isInstanceOf(RolePermissionNotFoundException.class);

        verify(rolePermissionRepository)
                .findByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
                        organizationId, roleId, permissionId);

        verify(rolePermissionRepository, never()).delete(any(RolePermission.class));
    }
    @Test
    @DisplayName("Should reject null dependencies")
    void test_21() {
        assertThatThrownBy(() ->
                new RolePermissionService(
                        null,
                        roleRepository,
                        permissionRepository
                ))
                .isInstanceOf(NullPointerException.class);

        assertThatThrownBy(() ->
                new RolePermissionService(
                        rolePermissionRepository,
                        null,
                        permissionRepository
                ))
                .isInstanceOf(NullPointerException.class);

        assertThatThrownBy(() ->
                new RolePermissionService(
                        rolePermissionRepository,
                        roleRepository,
                        null
                ))
                .isInstanceOf(NullPointerException.class);
    }
    @Test
    @DisplayName("Should reject null IDs in queries and revocation")
    void test_22() {
        RolePermissionId id = new RolePermissionId(roleId, permissionId);

        assertAll(
                () -> assertThatThrownBy(() ->
                        rolePermissionService.findById(null))
                        .isInstanceOf(NullPointerException.class),

                () -> assertThatThrownBy(() ->
                        rolePermissionService.findByOrganizationAndRoleAndPermission(
                                null, roleId, permissionId))
                        .isInstanceOf(NullPointerException.class),

                () -> assertThatThrownBy(() ->
                        rolePermissionService.findByOrganizationAndRoleAndPermission(
                                organizationId, null, permissionId))
                        .isInstanceOf(NullPointerException.class),

                () -> assertThatThrownBy(() ->
                        rolePermissionService.findByOrganizationAndRoleAndPermission(
                                organizationId, roleId, null))
                        .isInstanceOf(NullPointerException.class),

                () -> assertThatThrownBy(() ->
                        rolePermissionService.revokePermission(
                                null, roleId, permissionId))
                        .isInstanceOf(NullPointerException.class),

                () -> assertThatThrownBy(() ->
                        rolePermissionService.revokePermission(
                                organizationId, null, permissionId))
                        .isInstanceOf(NullPointerException.class),

                () -> assertThatThrownBy(() ->
                        rolePermissionService.revokePermission(
                                organizationId, roleId, null))
                        .isInstanceOf(NullPointerException.class)
        );

        verifyNoInteractions(rolePermissionRepository);
    }
    @Test
    @DisplayName("Should reject null IDs and pageable in list operations")
    void test_23() {
        Pageable pageable = PageRequest.of(0, 10);

        assertAll(
                () -> assertThatThrownBy(() ->
                        rolePermissionService.findAllByOrganizationAndRole(
                                null, roleId, pageable))
                        .isInstanceOf(NullPointerException.class),

                () -> assertThatThrownBy(() ->
                        rolePermissionService.findAllByOrganizationAndRole(
                                organizationId, null, pageable))
                        .isInstanceOf(NullPointerException.class),

                () -> assertThatThrownBy(() ->
                        rolePermissionService.findAllByOrganizationAndRole(
                                organizationId, roleId, null))
                        .isInstanceOf(NullPointerException.class),

                () -> assertThatThrownBy(() ->
                        rolePermissionService.findAllByOrganization(
                                null, pageable))
                        .isInstanceOf(NullPointerException.class),

                () -> assertThatThrownBy(() ->
                        rolePermissionService.findAllByOrganization(
                                organizationId, null))
                        .isInstanceOf(NullPointerException.class)
        );

        verifyNoInteractions(rolePermissionRepository);
    }
    @Test
    @DisplayName("Should reject role without ID")
    void test_24() {
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(permissionRepository.findById(permissionId))
                .thenReturn(Optional.of(permission));
        when(role.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(organizationId);
        when(role.getId()).thenReturn(null);

        assertThatThrownBy(() ->
                rolePermissionService.assignPermission(
                        organizationId, roleId, permissionId, assignedBy))
                .isInstanceOf(NullPointerException.class);

        verify(rolePermissionRepository, never()).save(any(RolePermission.class));
    }
}
