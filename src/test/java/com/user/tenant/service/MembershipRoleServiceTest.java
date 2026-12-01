package com.user.tenant.service;

import com.user.identity.entity.User;
import com.user.tenant.entity.*;
import com.user.tenant.enums.MembershipStatus;
import com.user.tenant.exception.*;
import com.user.tenant.repository.MembershipRoleRepository;
import com.user.tenant.repository.OrganizationMembershipRepository;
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

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class MembershipRoleServiceTest {

    @Mock
    private MembershipRoleRepository membershipRoleRepository;

    @Mock
    private OrganizationMembershipRepository membershipRepository;

    @Mock
    private OrganizationRoleRepository roleRepository;

    @Mock
    private OrganizationMembership membership;

    @Mock
    private OrganizationRole role;

    @Mock
    private Organization organization;

    @Mock
    private Organization anotherOrganization;

    @Mock
    private User assignedBy;

    @InjectMocks
    private MembershipRoleService membershipRoleService;

    private UUID membershipId;
    private UUID roleId;
    private UUID organizationId;

    @BeforeEach
    void setUp(){
        organizationId = UUID.randomUUID();
        roleId = UUID.randomUUID();
        membershipId = UUID.randomUUID();

    }

    @Test
    @DisplayName("Should assign role to active membership")
    void test_01() {
        when(membership.getId()).thenReturn(membershipId);

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(membership.getStatus()).thenReturn(MembershipStatus.ACTIVE);
        when(membership.getOrganization()).thenReturn(organization);
        when(role.getOrganization()).thenReturn(organization);
        when(role.getId()).thenReturn(roleId);
        when(organization.getId()).thenReturn(organizationId);

        when(membershipRoleRepository
                .existsByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId))
                .thenReturn(false);

        when(membershipRoleRepository.save(any(MembershipRole.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MembershipRole result = membershipRoleService.assignRole(
                membershipId, roleId, assignedBy, null);

        assertNotNull(result);

        verify(membershipRepository).findById(membershipId);
        verify(roleRepository).findById(roleId);
        verify(membershipRoleRepository)
                .existsByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId);
        verify(membershipRoleRepository).save(any(MembershipRole.class));
    }

    @Test
    @DisplayName("Should assign role with expiration date")
    void test_02() {
        when(membership.getId()).thenReturn(membershipId);

        Instant expiresAt = Instant.parse("2027-01-01T00:00:00Z");

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(membership.getStatus()).thenReturn(MembershipStatus.ACTIVE);
        when(membership.getOrganization()).thenReturn(organization);
        when(role.getOrganization()).thenReturn(organization);
        when(role.getId()).thenReturn(roleId);
        when(organization.getId()).thenReturn(organizationId);

        when(membershipRoleRepository
                .existsByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId))
                .thenReturn(false);

        when(membershipRoleRepository.save(any(MembershipRole.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MembershipRole result = membershipRoleService.assignRole(
                membershipId, roleId, assignedBy, expiresAt);

        assertNotNull(result);
        assertEquals(expiresAt, result.getExpiresAt());

        verify(membershipRoleRepository).save(any(MembershipRole.class));
    }

    @Test
    @DisplayName("Should reject duplicate role assignment")
    void test_03() {
        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(membership.getStatus()).thenReturn(MembershipStatus.ACTIVE);
        when(membership.getOrganization()).thenReturn(organization);
        when(role.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(organizationId);

        when(membershipRoleRepository
                .existsByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId))
                .thenReturn(true);

        assertThrows(
                MembershipRoleAlreadyExistsException.class,
                () -> membershipRoleService.assignRole(
                        membershipId, roleId, assignedBy, null)
        );

        verify(membershipRoleRepository)
                .existsByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId);

        verify(membershipRoleRepository, never())
                .save(any(MembershipRole.class));
    }

    @Test
    @DisplayName("Should reject assignment when membership does not exist")
    void test_04() {
        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.empty());

        assertThrows(
                OrganizationMembershipNotFoundException.class,
                () -> membershipRoleService.assignRole(
                        membershipId, roleId, assignedBy, null)
        );

        verify(membershipRepository).findById(membershipId);
        verifyNoInteractions(roleRepository);
        verifyNoInteractions(membershipRoleRepository);
    }

    @Test
    @DisplayName("Should reject assignment when role does not exist")
    void test_05() {
        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(roleRepository.findById(roleId))
                .thenReturn(Optional.empty());

        assertThrows(
                OrganizationRoleNotFoundException.class,
                () -> membershipRoleService.assignRole(
                        membershipId, roleId, assignedBy, null)
        );

        verify(membershipRepository).findById(membershipId);
        verify(roleRepository).findById(roleId);
        verifyNoInteractions(membershipRoleRepository);
    }

    @Test
    @DisplayName("Should reject assignment when membership is pending")
    void test_06() {
        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(membership.getStatus()).thenReturn(MembershipStatus.PENDING);

        assertThrows(
                OrganizationMembershipNotActiveException.class,
                () -> membershipRoleService.assignRole(
                        membershipId, roleId, assignedBy, null)
        );

        verify(membershipRepository).findById(membershipId);
        verify(roleRepository).findById(roleId);
        verifyNoInteractions(membershipRoleRepository);
    }

    @Test
    @DisplayName("Should reject assignment when membership is suspended")
    void test_07() {
        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(membership.getStatus()).thenReturn(MembershipStatus.SUSPENDED);

        assertThrows(
                OrganizationMembershipNotActiveException.class,
                () -> membershipRoleService.assignRole(
                        membershipId, roleId, assignedBy, null)
        );

        verify(membershipRepository).findById(membershipId);
        verify(roleRepository).findById(roleId);
        verifyNoInteractions(membershipRoleRepository);
    }

    @Test
    @DisplayName("Should reject assignment when membership is removed")
    void test_08() {
        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(membership.getStatus()).thenReturn(MembershipStatus.REMOVED);

        assertThrows(
                OrganizationMembershipNotActiveException.class,
                () -> membershipRoleService.assignRole(
                        membershipId, roleId, assignedBy, null)
        );

        verify(membershipRepository).findById(membershipId);
        verify(roleRepository).findById(roleId);
        verifyNoInteractions(membershipRoleRepository);
    }

    @Test
    @DisplayName("Should reject assignment when membership and role belong to different organizations")
    void test_09() {
        UUID anotherOrganizationId = UUID.randomUUID();

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(membership.getStatus()).thenReturn(MembershipStatus.ACTIVE);
        when(membership.getOrganization()).thenReturn(organization);
        when(role.getOrganization()).thenReturn(anotherOrganization);
        when(organization.getId()).thenReturn(organizationId);
        when(anotherOrganization.getId()).thenReturn(anotherOrganizationId);

        assertThrows(
                IllegalArgumentException.class,
                () -> membershipRoleService.assignRole(
                        membershipId, roleId, assignedBy, null)
        );

        verify(organization).getId();
        verify(anotherOrganization).getId();
        verifyNoInteractions(membershipRoleRepository);
    }

    @Test
    @DisplayName("Should reject assignment when membership ID is null")
    void test_10() {
        assertThrows(
                NullPointerException.class,
                () -> membershipRoleService.assignRole(
                        null, roleId, assignedBy, null)
        );

        verifyNoInteractions(membershipRepository);
        verifyNoInteractions(roleRepository);
        verifyNoInteractions(membershipRoleRepository);
    }

    @Test
    @DisplayName("Should reject assignment when role ID is null")
    void test_11() {
        assertThrows(
                NullPointerException.class,
                () -> membershipRoleService.assignRole(
                        membershipId, null, assignedBy, null)
        );

        verifyNoInteractions(membershipRepository);
        verifyNoInteractions(roleRepository);
        verifyNoInteractions(membershipRoleRepository);
    }

    @Test
    @DisplayName("Should reject assignment when membership organization ID is null")
    void test_12() {
        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(membership.getStatus()).thenReturn(MembershipStatus.ACTIVE);
        when(membership.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(null);

        assertThrows(
                NullPointerException.class,
                () -> membershipRoleService.assignRole(
                        membershipId, roleId, assignedBy, null)
        );

        verify(organization).getId();
        verifyNoInteractions(membershipRoleRepository);
    }
    @Test
    @DisplayName("Should find membership role assignment by ID")
    void test_13() {
        MembershipRoleId id = new MembershipRoleId(membershipId, roleId);

        MembershipRole membershipRole = mock(MembershipRole.class);

        when(membershipRoleRepository.findById(id))
                .thenReturn(Optional.of(membershipRole));

        MembershipRole result = membershipRoleService.findById(id);

        assertNotNull(result);
        assertSame(membershipRole, result);

        verify(membershipRoleRepository).findById(id);
    }
    @Test
    @DisplayName("Should find membership role assignment by membership and role")
    void test_14() {
        MembershipRole membershipRole = mock(MembershipRole.class);

        when(membershipRoleRepository
                .findByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId))
                .thenReturn(Optional.of(membershipRole));

        MembershipRole result = membershipRoleService
                .findByMembershipAndRole(membershipId, roleId);

        assertNotNull(result);
        assertSame(membershipRole, result);

        verify(membershipRoleRepository)
                .findByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId);
    }
    @Test
    @DisplayName("Should reject search when membership role assignment does not exist")
    void test_15() {
        when(membershipRoleRepository
                .findByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId))
                .thenReturn(Optional.empty());

        assertThrows(
                MembershipRoleNotFoundException.class,
                () -> membershipRoleService
                        .findByMembershipAndRole(membershipId, roleId)
        );

        verify(membershipRoleRepository)
                .findByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId);
    }
    @Test
    @DisplayName("Should find all membership role assignments by membership")
    void test_16() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<MembershipRole> expected = new PageImpl<>(List.of(
                mock(MembershipRole.class),
                mock(MembershipRole.class)
        ));

        when(membershipRoleRepository
                .findAllByOrganizationMembership_Id(membershipId, pageable))
                .thenReturn(expected);

        Page<MembershipRole> result = membershipRoleService
                .findAllByMembership(membershipId, pageable);

        assertNotNull(result);
        assertEquals(2, result.getTotalElements());
        assertSame(expected, result);

        verify(membershipRoleRepository)
                .findAllByOrganizationMembership_Id(membershipId, pageable);
    }
    @Test
    @DisplayName("Should find all membership role assignments by role")
    void test_17() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<MembershipRole> expected = new PageImpl<>(List.of(
                mock(MembershipRole.class),
                mock(MembershipRole.class)
        ));

        when(membershipRoleRepository
                .findAllByOrganizationRole_Id(roleId, pageable))
                .thenReturn(expected);

        Page<MembershipRole> result = membershipRoleService
                .findAllByRole(roleId, pageable);

        assertNotNull(result);
        assertEquals(2, result.getTotalElements());
        assertSame(expected, result);

        verify(membershipRoleRepository)
                .findAllByOrganizationRole_Id(roleId, pageable);
    }
    @Test
    @DisplayName("Should find all membership role assignments without expiration")
    void test_18() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<MembershipRole> expected = new PageImpl<>(List.of(
                mock(MembershipRole.class),
                mock(MembershipRole.class)
        ));

        when(membershipRoleRepository
                .findAllByOrganizationMembership_IdAndExpiresAtIsNull(
                        membershipId, pageable))
                .thenReturn(expected);

        Page<MembershipRole> result = membershipRoleService
                .findAllWithoutExpirationByMembership(membershipId, pageable);

        assertNotNull(result);
        assertEquals(2, result.getTotalElements());
        assertSame(expected, result);

        verify(membershipRoleRepository)
                .findAllByOrganizationMembership_IdAndExpiresAtIsNull(
                        membershipId, pageable);
    }
    @Test
    @DisplayName("Should revoke existing membership role assignment")
    void test_19() {
        MembershipRole membershipRole = mock(MembershipRole.class);

        when(membershipRoleRepository
                .findByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId))
                .thenReturn(Optional.of(membershipRole));

        membershipRoleService.revokeRole(membershipId, roleId);

        verify(membershipRoleRepository)
                .findByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId);

        verify(membershipRoleRepository).delete(membershipRole);
    }
    @Test
    @DisplayName("Should reject revocation when membership role assignment does not exist")
    void test_20() {
        when(membershipRoleRepository
                .findByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId))
                .thenReturn(Optional.empty());

        assertThrows(
                MembershipRoleNotFoundException.class,
                () -> membershipRoleService.revokeRole(membershipId, roleId)
        );

        verify(membershipRoleRepository)
                .findByOrganizationMembership_IdAndOrganizationRole_Id(
                        membershipId, roleId);

        verify(membershipRoleRepository, never())
                .delete(any(MembershipRole.class));
    }
    @Test
    @DisplayName("Should reject null dependencies")
    void test_21() {
        assertAll(
                () -> assertThrows(
                        NullPointerException.class,
                        () -> new MembershipRoleService(
                                null,
                                membershipRepository,
                                roleRepository
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> new MembershipRoleService(
                                membershipRoleRepository,
                                null,
                                roleRepository
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> new MembershipRoleService(
                                membershipRoleRepository,
                                membershipRepository,
                                null
                        )
                )
        );
    }
    @Test
    @DisplayName("Should reject null IDs in queries and revocation")
    void test_22() {
        assertAll(
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipRoleService.findById(null)
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipRoleService.findByMembershipAndRole(
                                null, roleId
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipRoleService.findByMembershipAndRole(
                                membershipId, null
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipRoleService.revokeRole(
                                null, roleId
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipRoleService.revokeRole(
                                membershipId, null
                        )
                )
        );

        verifyNoInteractions(membershipRoleRepository);
    }
    @Test
    @DisplayName("Should reject null IDs and Pageable in listing methods")
    void test_23() {
        Pageable pageable = PageRequest.of(0, 10);

        assertAll(
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipRoleService.findAllByMembership(
                                null, pageable
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipRoleService.findAllByMembership(
                                membershipId, null
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipRoleService.findAllByRole(
                                null, pageable
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipRoleService.findAllByRole(
                                roleId, null
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipRoleService.findAllWithoutExpirationByMembership(
                                null, pageable
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipRoleService.findAllWithoutExpirationByMembership(
                                membershipId, null
                        )
                )
        );

        verifyNoInteractions(membershipRoleRepository);
    }
    @Test
    @DisplayName("Should reject role whose organization has no ID")
    void test_24() {
        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(membership.getStatus())
                .thenReturn(MembershipStatus.ACTIVE);

        when(membership.getOrganization())
                .thenReturn(organization);

        when(role.getOrganization())
                .thenReturn(anotherOrganization);

        when(organization.getId())
                .thenReturn(organizationId);

        when(anotherOrganization.getId())
                .thenReturn(null);

        assertThrows(
                NullPointerException.class,
                () -> membershipRoleService.assignRole(
                        membershipId,
                        roleId,
                        assignedBy,
                        null
                )
        );

        verify(membershipRoleRepository, never())
                .save(any(MembershipRole.class));
    }
}
