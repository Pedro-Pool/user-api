package com.user.tenant.service;

import com.user.tenant.entity.Organization;
import com.user.tenant.entity.OrganizationRole;
import com.user.tenant.exception.OrganizationRoleAlreadyExistsException;
import com.user.tenant.exception.OrganizationRoleNotFoundException;
import com.user.tenant.repository.OrganizationRoleRepository;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizationRoleServiceTest {

    @Mock
    private OrganizationRoleRepository organizationRoleRepository;

    @InjectMocks
    private OrganizationRoleService organizationRoleService;

    private Organization organization;
    private UUID organizationId;

    @BeforeEach
    void setUp() {
        organizationId = UUID.randomUUID();

        organization = mock(Organization.class);
    }
    @Test
    @DisplayName("Should create a role with valid data")
    void test_01() {
        when(organization.getId()).thenReturn(organizationId);

        String code = "ADMIN";
        String name = "Administrator";
        String description = "Organization administrator";

        OrganizationRole savedRole = new OrganizationRole(
                organization,
                code,
                name,
                description
        );

        when(organizationRoleRepository.existsByOrganization_IdAndCode(organizationId, code))
                .thenReturn(false);

        when(organizationRoleRepository.save(any(OrganizationRole.class)))
                .thenReturn(savedRole);

        OrganizationRole result = organizationRoleService.create(
                organization,
                code,
                name,
                description
        );

        assertNotNull(result);
        assertEquals(code, result.getCode());
        assertEquals(name, result.getName());
        assertEquals(description, result.getDescription());

        verify(organizationRoleRepository).existsByOrganization_IdAndCode(organizationId, code);
        verify(organizationRoleRepository).save(any(OrganizationRole.class));
    }

    @Test
    @DisplayName("Should reject the creation of a role with a duplicate code")
    void test_02() {
        when(organization.getId()).thenReturn(organizationId);

        String code = "ADMIN";

        when(organizationRoleRepository.existsByOrganization_IdAndCode(organizationId, code))
                .thenReturn(true);

        assertThrows(
                OrganizationRoleAlreadyExistsException.class,
                () -> organizationRoleService.create(
                        organization,
                        code,
                        "Administrator",
                        "Organization administrator"
                )
        );

        verify(organizationRoleRepository).existsByOrganization_IdAndCode(organizationId, code);
        verify(organizationRoleRepository, never()).save(any(OrganizationRole.class));
    }

    @Test
    @DisplayName("Should rejected when the organization is void")
    void test_03() {
        assertThrows(
                NullPointerException.class,
                () -> organizationRoleService.create(
                        null,
                        "ADMIN",
                        "Administrator",
                        "Organization administrator"
                )
        );

        verifyNoInteractions(organizationRoleRepository);
    }

    @Test
    @DisplayName("Should reject creation when the organization lacks an ID")
    void test_04() {
        Organization organizationWithoutId = mock(Organization.class);

        assertThrows(
                NullPointerException.class,
                () -> organizationRoleService.create(
                        organizationWithoutId,
                        "ADMIN",
                        "Administrator",
                        "Organization administrator"
                )
        );

        verify(organizationWithoutId).getId();
        verifyNoInteractions(organizationRoleRepository);
    }

    @Test
    @DisplayName("Should reject creation when the code is invalid")
    void test_05() {
        when(organization.getId()).thenReturn(organizationId);

        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> organizationRoleService.create(
                                organization,
                                null,
                                "Administrator",
                                "Organization administrator"
                        )
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> organizationRoleService.create(
                                organization,
                                "   ",
                                "Administrator",
                                "Organization administrator"
                        )
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> organizationRoleService.create(
                                organization,
                                "A".repeat(61),
                                "Administrator",
                                "Organization administrator"
                        )
                )
        );

        verify(organizationRoleRepository, never()).save(any(OrganizationRole.class));
    }
    @Test
    @DisplayName("Should find an organization role by ID")
    void test_06() {
        UUID roleId = UUID.randomUUID();

        OrganizationRole role = mock(OrganizationRole.class);

        when(organizationRoleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        OrganizationRole result = organizationRoleService.findById(roleId);

        assertNotNull(result);
        assertEquals(role, result);

        verify(organizationRoleRepository).findById(roleId);
    }

    @Test
    @DisplayName("Should throw exception when organization role ID does not exist")
    void test_07() {
        UUID roleId = UUID.randomUUID();

        when(organizationRoleRepository.findById(roleId))
                .thenReturn(Optional.empty());

        assertThrows(
                OrganizationRoleNotFoundException.class,
                () -> organizationRoleService.findById(roleId)
        );

        verify(organizationRoleRepository).findById(roleId);
    }

    @Test
    @DisplayName("Should find an organization role by organization ID and code")
    void test_08() {
        String code = "ADMIN";
        OrganizationRole role = mock(OrganizationRole.class);

        when(organizationRoleRepository.findByOrganization_IdAndCode(organizationId, code))
                .thenReturn(Optional.of(role));

        OrganizationRole result = organizationRoleService.findByOrganizationAndCode(
                organizationId,
                code
        );

        assertNotNull(result);
        assertEquals(role, result);

        verify(organizationRoleRepository)
                .findByOrganization_IdAndCode(organizationId, code);
    }

    @Test
    @DisplayName("Should throw exception when organization role code does not exist")
    void test_09() {
        String code = "ADMIN";

        when(organizationRoleRepository.findByOrganization_IdAndCode(organizationId, code))
                .thenReturn(Optional.empty());

        assertThrows(
                OrganizationRoleNotFoundException.class,
                () -> organizationRoleService.findByOrganizationAndCode(
                        organizationId,
                        code
                )
        );

        verify(organizationRoleRepository)
                .findByOrganization_IdAndCode(organizationId, code);
    }

    @Test
    @DisplayName("Should normalize organization role code when searching")
    void test_10() {
        String inputCode = "  admin  ";
        String normalizedCode = "ADMIN";

        OrganizationRole role = mock(OrganizationRole.class);

        when(organizationRoleRepository.findByOrganization_IdAndCode(
                organizationId,
                normalizedCode
        )).thenReturn(Optional.of(role));

        OrganizationRole result = organizationRoleService.findByOrganizationAndCode(
                organizationId,
                inputCode
        );

        assertNotNull(result);
        assertEquals(role, result);

        verify(organizationRoleRepository)
                .findByOrganization_IdAndCode(organizationId, normalizedCode);
    }
    @Test
    @DisplayName("Should find all organization roles")
    void test_11() {
        Pageable pageable = PageRequest.of(0, 10);

        OrganizationRole role = mock(OrganizationRole.class);

        Page<OrganizationRole> expectedPage = new PageImpl<>(List.of(role));

        when(organizationRoleRepository.findAllByOrganization_Id(organizationId, pageable))
                .thenReturn(expectedPage);

        Page<OrganizationRole> result = organizationRoleService.findAllByOrganization(
                organizationId,
                pageable
        );

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(role, result.getContent().getFirst());

        verify(organizationRoleRepository).findAllByOrganization_Id(organizationId, pageable);
    }

    @Test
    @DisplayName("Should find system organization roles")
    void test_12() {
        Pageable pageable = PageRequest.of(0, 10);
        boolean systemRole = true;

        OrganizationRole role = mock(OrganizationRole.class);

        Page<OrganizationRole> expectedPage = new PageImpl<>(List.of(role));

        when(organizationRoleRepository.findAllByOrganization_IdAndSystemRole(
                organizationId,
                systemRole,
                pageable
        )).thenReturn(expectedPage);

        Page<OrganizationRole> result = organizationRoleService.findAllByOrganizationAndSystemRole(
                organizationId,
                systemRole,
                pageable
        );

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(role, result.getContent().getFirst());

        verify(organizationRoleRepository)
                .findAllByOrganization_IdAndSystemRole(organizationId, systemRole, pageable);
    }

    @Test
    @DisplayName("Should find custom organization roles")
    void test_13() {
        Pageable pageable = PageRequest.of(0, 10);
        boolean systemRole = false;

        OrganizationRole role = mock(OrganizationRole.class);

        Page<OrganizationRole> expectedPage = new PageImpl<>(List.of(role));

        when(organizationRoleRepository.findAllByOrganization_IdAndSystemRole(
                organizationId,
                systemRole,
                pageable
        )).thenReturn(expectedPage);

        Page<OrganizationRole> result = organizationRoleService.findAllByOrganizationAndSystemRole(
                organizationId,
                systemRole,
                pageable
        );

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(role, result.getContent().getFirst());

        verify(organizationRoleRepository)
                .findAllByOrganization_IdAndSystemRole(organizationId, systemRole, pageable);
    }
    @Test
    @DisplayName("Should update organization role name")
    void test_14() {
        UUID roleId = UUID.randomUUID();
        String newName = "Manager";

        OrganizationRole role = mock(OrganizationRole.class);

        when(organizationRoleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(organizationRoleRepository.save(role))
                .thenReturn(role);

        OrganizationRole result = organizationRoleService.updateName(roleId, newName);

        assertNotNull(result);

        verify(organizationRoleRepository).findById(roleId);
        verify(role).updateName(newName);
        verify(organizationRoleRepository).save(role);
    }

    @Test
    @DisplayName("Should update organization role description")
    void test_15() {
        UUID roleId = UUID.randomUUID();
        String newDescription = "Manages organization operations";

        OrganizationRole role = mock(OrganizationRole.class);

        when(organizationRoleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(organizationRoleRepository.save(role))
                .thenReturn(role);

        OrganizationRole result = organizationRoleService.updateDescription(
                roleId,
                newDescription
        );

        assertNotNull(result);

        verify(organizationRoleRepository).findById(roleId);
        verify(role).updateDescription(newDescription);
        verify(organizationRoleRepository).save(role);
    }

    @Test
    @DisplayName("Should throw exception when updating name of nonexistent organization role")
    void test_16() {
        UUID roleId = UUID.randomUUID();

        when(organizationRoleRepository.findById(roleId))
                .thenReturn(Optional.empty());

        assertThrows(
                OrganizationRoleNotFoundException.class,
                () -> organizationRoleService.updateName(roleId, "Manager")
        );

        verify(organizationRoleRepository).findById(roleId);
        verify(organizationRoleRepository, never()).save(any(OrganizationRole.class));
    }

    @Test
    @DisplayName("Should throw exception when updating description of nonexistent organization role")
    void test_17() {
        UUID roleId = UUID.randomUUID();

        when(organizationRoleRepository.findById(roleId))
                .thenReturn(Optional.empty());

        assertThrows(
                OrganizationRoleNotFoundException.class,
                () -> organizationRoleService.updateDescription(
                        roleId,
                        "Manages organization operations"
                )
        );

        verify(organizationRoleRepository).findById(roleId);
        verify(organizationRoleRepository, never()).save(any(OrganizationRole.class));
    }
    @Test
    @DisplayName("Should reject null IDs in queries and updates")
    void test_18() {
        assertAll(
                () -> assertThrows(
                        NullPointerException.class,
                        () -> organizationRoleService.findById(null)
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> organizationRoleService.findByOrganizationAndCode(null, "ADMIN")
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> organizationRoleService.findAllByOrganization(null, PageRequest.of(0, 10))
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> organizationRoleService.findAllByOrganizationAndSystemRole(
                                null,
                                true,
                                PageRequest.of(0, 10)
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> organizationRoleService.updateName(null, "Manager")
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> organizationRoleService.updateDescription(null, "Description")
                )
        );

        verifyNoInteractions(organizationRoleRepository);
    }
    @Test
    @DisplayName("Should reject null Pageable in listings")
    void test_19() {
        assertAll(
                () -> assertThrows(
                        NullPointerException.class,
                        () -> organizationRoleService.findAllByOrganization(organizationId, null)
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> organizationRoleService.findAllByOrganizationAndSystemRole(
                                organizationId,
                                true,
                                null
                        )
                )
        );

        verifyNoInteractions(organizationRoleRepository);
    }
    @Test
    @DisplayName("Should reject invalid organization role name and description")
    void test_20() {
        UUID roleId = UUID.randomUUID();

        OrganizationRole role = mock(OrganizationRole.class);

        when(organizationRoleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        doThrow(new IllegalArgumentException("Invalid role name"))
                .when(role).updateName(" ");

        doThrow(new IllegalArgumentException("Invalid role description"))
                .when(role).updateDescription("A".repeat(256));

        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> organizationRoleService.updateName(roleId, " ")
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> organizationRoleService.updateDescription(roleId, "A".repeat(256))
                )
        );

        verify(organizationRoleRepository, times(2)).findById(roleId);
        verify(organizationRoleRepository, never()).save(any(OrganizationRole.class));
    }
}