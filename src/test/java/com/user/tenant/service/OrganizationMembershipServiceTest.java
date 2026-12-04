package com.user.tenant.service;

import com.user.identity.entity.User;
import com.user.identity.repository.UserRepository;
import com.user.security.authentication.AuthenticatedUserContext;
import com.user.security.authorization.CurrentUserAuthorizationService;
import com.user.security.context.TenantContext;
import com.user.tenant.entity.Organization;
import com.user.tenant.entity.OrganizationMembership;
import com.user.tenant.enums.MembershipStatus;
import com.user.tenant.exception.OrganizationMembershipAlreadyExistsException;
import com.user.tenant.exception.OrganizationMembershipNotFoundException;
import com.user.tenant.repository.OrganizationMembershipRepository;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizationMembershipServiceTest {

    @Mock
    private OrganizationMembershipRepository membershipRepository;

    @Mock
    private AuthenticatedUserContext authenticatedUserContext;

    @Mock
    private CurrentUserAuthorizationService currentUserAuthorizationService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private OrganizationMembershipService membershipService;

    private Organization organization;
    private User user;

    @BeforeEach
    void setUp() {
        organization = mock(Organization.class);
        user = mock(User.class);
    }

    @Test
    @DisplayName("Should create membership when it does not exist")
    void test_01() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID currentUserId = UUID.randomUUID();

        User currentUser = mock(User.class);

        when(organization.getId()).thenReturn(organizationId);
        when(user.getId()).thenReturn(userId);

        when(userRepository.findByIdAndDeletedAtIsNull(userId))
                .thenReturn(Optional.of(user));

        when(authenticatedUserContext.getCurrentUserId())
                .thenReturn(currentUserId);

        when(userRepository.findByIdAndDeletedAtIsNull(currentUserId))
                .thenReturn(Optional.of(currentUser));

        when(membershipRepository.findByOrganization_IdAndUser_Id(
                organizationId,
                userId
        )).thenReturn(Optional.empty());

        OrganizationMembership savedMembership =
                mock(OrganizationMembership.class);

        when(membershipRepository.save(any(OrganizationMembership.class)))
                .thenReturn(savedMembership);

        TenantContext.setOrganizationId(organizationId);

        try {
            OrganizationMembership result =
                    membershipService.create(organization, user);

            assertSame(savedMembership, result);

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

            verify(membershipRepository).findByOrganization_IdAndUser_Id(
                    organizationId,
                    userId
            );

            verify(membershipRepository).save(any(OrganizationMembership.class));
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("Should throw exception when membership already exists as pending")
    void test_02() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID currentUserId = UUID.randomUUID();

        User currentUser = mock(User.class);

        when(organization.getId()).thenReturn(organizationId);
        when(user.getId()).thenReturn(userId);

        when(authenticatedUserContext.getCurrentUserId())
                .thenReturn(currentUserId);

        when(userRepository.findByIdAndDeletedAtIsNull(userId))
                .thenReturn(Optional.of(user));

        when(userRepository.findByIdAndDeletedAtIsNull(currentUserId))
                .thenReturn(Optional.of(currentUser));

        OrganizationMembership existingMembership =
                mock(OrganizationMembership.class);

        when(existingMembership.getStatus())
                .thenReturn(MembershipStatus.PENDING);

        when(membershipRepository.findByOrganization_IdAndUser_Id(
                organizationId,
                userId
        )).thenReturn(Optional.of(existingMembership));

        TenantContext.setOrganizationId(organizationId);

        try {
            assertThrows(
                    OrganizationMembershipAlreadyExistsException.class,
                    () -> membershipService.create(organization, user)
            );

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

            verify(membershipRepository, never()).save(any());
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("Should throw exception when membership already exists as active")
    void test_03() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID currentUserId = UUID.randomUUID();

        User currentUser = mock(User.class);

        when(organization.getId()).thenReturn(organizationId);
        when(user.getId()).thenReturn(userId);

        when(authenticatedUserContext.getCurrentUserId())
                .thenReturn(currentUserId);

        when(userRepository.findByIdAndDeletedAtIsNull(userId))
                .thenReturn(Optional.of(user));

        when(userRepository.findByIdAndDeletedAtIsNull(currentUserId))
                .thenReturn(Optional.of(currentUser));

        TenantContext.setOrganizationId(organizationId);
        
        OrganizationMembership existingMembership =
                mock(OrganizationMembership.class);

        when(existingMembership.getStatus())
                .thenReturn(MembershipStatus.ACTIVE);

        when(membershipRepository.findByOrganization_IdAndUser_Id(
                organization.getId(),
                user.getId()
        )).thenReturn(Optional.of(existingMembership));

         
        assertThrows(
                OrganizationMembershipAlreadyExistsException.class,
                () -> membershipService.create(organization, user)
        );

        verify(membershipRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw exception when membership already exists as suspended")
    void test_04() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID currentUserId = UUID.randomUUID();

        User currentUser = mock(User.class);

        when(organization.getId()).thenReturn(organizationId);
        when(user.getId()).thenReturn(userId);

        when(authenticatedUserContext.getCurrentUserId())
                .thenReturn(currentUserId);

        when(userRepository.findByIdAndDeletedAtIsNull(userId))
                .thenReturn(Optional.of(user));

        when(userRepository.findByIdAndDeletedAtIsNull(currentUserId))
                .thenReturn(Optional.of(currentUser));

        TenantContext.setOrganizationId(organizationId);
        
        OrganizationMembership existingMembership =
                mock(OrganizationMembership.class);

        when(existingMembership.getStatus())
                .thenReturn(MembershipStatus.SUSPENDED);

        when(membershipRepository.findByOrganization_IdAndUser_Id(
                organization.getId(),
                user.getId()
        )).thenReturn(Optional.of(existingMembership));

         
        assertThrows(
                OrganizationMembershipAlreadyExistsException.class,
                () -> membershipService.create(organization, user)
        );

        verify(membershipRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should invite again when membership was removed")
    void test_05() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID currentUserId = UUID.randomUUID();

        User currentUser = mock(User.class);

        when(organization.getId()).thenReturn(organizationId);
        when(user.getId()).thenReturn(userId);

        when(authenticatedUserContext.getCurrentUserId())
                .thenReturn(currentUserId);

        when(userRepository.findByIdAndDeletedAtIsNull(userId))
                .thenReturn(Optional.of(user));

        when(userRepository.findByIdAndDeletedAtIsNull(currentUserId))
                .thenReturn(Optional.of(currentUser));

        OrganizationMembership existingMembership =
                mock(OrganizationMembership.class);

        when(existingMembership.getStatus())
                .thenReturn(MembershipStatus.REMOVED);

        when(membershipRepository.findByOrganization_IdAndUser_Id(
                organizationId,
                userId
        )).thenReturn(Optional.of(existingMembership));

        when(membershipRepository.save(existingMembership))
                .thenReturn(existingMembership);

        TenantContext.setOrganizationId(organizationId);

        try {
            OrganizationMembership result =
                    membershipService.create(organization, user);

            assertSame(existingMembership, result);

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

            verify(existingMembership).inviteAgain(currentUser);
            verify(membershipRepository).save(existingMembership);
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("Should find membership by id when user has permission")
    void test_06() {
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findByIdAndOrganization_Id(
                membershipId,
                organizationId
        )).thenReturn(Optional.of(membership));

        TenantContext.setOrganizationId(organizationId);

        try {
            OrganizationMembership result =
                    membershipService.findById(membershipId);

            assertSame(membership, result);

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");
            verify(membershipRepository).findByIdAndOrganization_Id(membershipId, organizationId);
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("Should throw exception when membership id does not exist")
    void test_07() {
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        TenantContext.setOrganizationId(organizationId);

        when(membershipRepository.findByIdAndOrganization_Id(
                membershipId,
                organizationId
        )).thenReturn(Optional.empty());

        try {
            assertThrows(
                    OrganizationMembershipNotFoundException.class,
                    () -> membershipService.findById(membershipId)
            );

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

            verify(membershipRepository)
                    .findByIdAndOrganization_Id(membershipId, organizationId);
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("Should find membership by organization and user")
    void test_08() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findByOrganization_IdAndUser_Id(
                organizationId, userId
        )).thenReturn(Optional.of(membership));

        TenantContext.setOrganizationId(organizationId);

        try {
            OrganizationMembership result =
                    membershipService.findByOrganizationAndUser(
                            organizationId, userId
                    );

            assertSame(membership, result);

            verify(membershipRepository)
                    .findByOrganization_IdAndUser_Id(organizationId, userId);

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("Should throw exception when membership does not exist for organization and user")
    void test_09() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(membershipRepository.findByOrganization_IdAndUser_Id(
                organizationId, userId
        )).thenReturn(Optional.empty());

        TenantContext.setOrganizationId(organizationId);

        try {
            assertThrows(
                    OrganizationMembershipNotFoundException.class,
                    () -> membershipService.findByOrganizationAndUser(
                            organizationId, userId
                    )
            );

            verify(membershipRepository)
                    .findByOrganization_IdAndUser_Id(organizationId, userId);
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("Should find all memberships by organization")
    void test_10() {
        UUID organizationId = UUID.randomUUID();
        Pageable pageable = PageRequest.of(0, 10);

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        Page<OrganizationMembership> expectedPage =
                new PageImpl<>(List.of(membership), pageable, 1);

        when(membershipRepository.findAllByOrganization_Id(
                organizationId, pageable
        )).thenReturn(expectedPage);

        TenantContext.setOrganizationId(organizationId);

        try {
            Page<OrganizationMembership> result =
                    membershipService.findAllByOrganization(
                            organizationId, pageable
                    );

            assertSame(expectedPage, result);
            assertEquals(1, result.getTotalElements());

            verify(membershipRepository)
                    .findAllByOrganization_Id(organizationId, pageable);
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("Should find all memberships by organization and status")
    void test_11() {
        UUID organizationId = UUID.randomUUID();
        MembershipStatus status = MembershipStatus.ACTIVE;
        Pageable pageable = PageRequest.of(0, 10);

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        Page<OrganizationMembership> expectedPage =
                new PageImpl<>(List.of(membership), pageable, 1);

        when(membershipRepository.findAllByOrganization_IdAndStatus(
                organizationId, status, pageable
        )).thenReturn(expectedPage);

        TenantContext.setOrganizationId(organizationId);

        try {
            Page<OrganizationMembership> result =
                    membershipService.findAllByOrganizationAndStatus(
                            organizationId, status, pageable
                    );

            assertSame(expectedPage, result);
            assertEquals(1, result.getTotalElements());

            verify(membershipRepository)
                    .findAllByOrganization_IdAndStatus(
                            organizationId, status, pageable
                    );
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("Should find all memberships by user")
    void test_12() {
        UUID userId = UUID.randomUUID();
        Pageable pageable = PageRequest.of(0, 10);

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        Page<OrganizationMembership> expectedPage =
                new PageImpl<>(List.of(membership), pageable, 1);

        when(authenticatedUserContext.getCurrentUserId())
                .thenReturn(userId);

        when(membershipRepository.findAllByUser_Id(
                userId,
                pageable
        )).thenReturn(expectedPage);

        Page<OrganizationMembership> result =
                membershipService.findAllByUser(userId, pageable);

        assertSame(expectedPage, result);
        assertEquals(1, result.getTotalElements());

        verify(membershipRepository)
                .findAllByUser_Id(userId, pageable);

        verifyNoInteractions(currentUserAuthorizationService);
    }

    @Test
    @DisplayName("Should accept invitation when authenticated user owns membership")
    void test_13() {
        UUID membershipId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findByIdAndUser_Id(membershipId, userId))
                .thenReturn(Optional.of(membership));

        when(authenticatedUserContext.getCurrentUserId()).thenReturn(userId);

        when(membershipRepository.save(membership))
                .thenReturn(membership);

        OrganizationMembership result =
                membershipService.acceptInvitation(membershipId);

        assertSame(membership, result);

        verify(authenticatedUserContext).getCurrentUserId();
        verify(membership).acceptInvitation();
        verify(membershipRepository).save(membership);
    }

    @Test
    @DisplayName("Should suspend active membership when user has permission")
    void test_14() {
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        OrganizationMembership membership = mock(OrganizationMembership.class);

        when(membershipRepository.findByIdAndOrganization_Id(
                membershipId,
                organizationId
        )).thenReturn(Optional.of(membership));



        TenantContext.setOrganizationId(organizationId);

        when(membershipRepository.save(membership))
                .thenReturn(membership);

        OrganizationMembership result = membershipService.suspend(membershipId);

        assertSame(membership, result);

        verify(currentUserAuthorizationService)
                .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

        verify(membership).suspend();
        verify(membershipRepository).save(membership);

        TenantContext.clear();
    }

    @Test
    @DisplayName("Should reactivate suspended membership when user has permission")
    void test_15() {
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findByIdAndOrganization_Id(
                membershipId,
                organizationId
        )).thenReturn(Optional.of(membership));



        when(membershipRepository.save(membership))
                .thenReturn(membership);

        TenantContext.setOrganizationId(organizationId);

        try {
            OrganizationMembership result =
                    membershipService.reactivate(membershipId);

            assertSame(membership, result);

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

            verify(membership).reactivate();
            verify(membershipRepository).save(membership);
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("Should remove membership when user has permission")
    void test_16() {
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findByIdAndOrganization_Id(
                membershipId,
                organizationId
        )).thenReturn(Optional.of(membership));

        when(membershipRepository.save(membership))
                .thenReturn(membership);

        TenantContext.setOrganizationId(organizationId);

        try {
            OrganizationMembership result =
                    membershipService.remove(membershipId);

            assertSame(membership, result);

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");
            verify(membership).remove();
            verify(membershipRepository).save(membership);
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("Should reject null arguments when creating membership")
    void test_17() {
        assertAll(
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.create(null, user)
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.create(organization, null)
                )
        );

        verifyNoInteractions(membershipRepository);
    }

    @Test
    @DisplayName("Should reject null arguments in membership operations and queries")
    void test_18() {
        assertAll(
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.findById(null)
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.findByOrganizationAndUser(
                                null, UUID.randomUUID()
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.findByOrganizationAndUser(
                                UUID.randomUUID(), null
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.findAllByOrganization(
                                null, PageRequest.of(0, 10)
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.findAllByOrganization(
                                UUID.randomUUID(), null
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.findAllByOrganizationAndStatus(
                                null, MembershipStatus.ACTIVE, PageRequest.of(0, 10)
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.findAllByOrganizationAndStatus(
                                UUID.randomUUID(), null, PageRequest.of(0, 10)
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.findAllByOrganizationAndStatus(
                                UUID.randomUUID(), MembershipStatus.ACTIVE, null
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.findAllByUser(
                                null, PageRequest.of(0, 10)
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.findAllByUser(
                                UUID.randomUUID(), null
                        )
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.acceptInvitation(null)
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.suspend(null)
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.reactivate(null)
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.remove(null)
                )
        );

        verifyNoInteractions(membershipRepository);
    }

    @Test
    @DisplayName("Should reject organization without ID when creating membership")
    void test_19() {
        when(organization.getId()).thenReturn(null);

        assertThrows(
                NullPointerException.class,
                () -> membershipService.create(organization, user)
        );

        verify(organization).getId();
        verify(user, never()).getId();
        verifyNoInteractions(membershipRepository);
    }

    @Test
    @DisplayName("Should reject user without ID when creating membership")
    void test_20() {
        when(organization.getId()).thenReturn(UUID.randomUUID());
        when(user.getId()).thenReturn(null);

        assertThrows(
                NullPointerException.class,
                () -> membershipService.create(organization, user)
        );

        verify(organization).getId();
        verify(user).getId();
        verifyNoInteractions(membershipRepository);
    }
    @Test
    @DisplayName("Should not find another user's invitation")
    void test_21() {
        UUID membershipId = UUID.randomUUID();
        UUID currentUserId = UUID.randomUUID();

        when(authenticatedUserContext.getCurrentUserId())
                .thenReturn(currentUserId);

        when(membershipRepository.findByIdAndUser_Id(membershipId, currentUserId))
                .thenReturn(Optional.empty());

        assertThrows(
                OrganizationMembershipNotFoundException.class,
                () -> membershipService.acceptInvitation(membershipId)
        );

        verify(membershipRepository)
                .findByIdAndUser_Id(membershipId, currentUserId);

        verify(membershipRepository, never()).save(any());
    }
    @Test
    @DisplayName("Should deny accepting invitation when user is not authenticated")
    void test_22() {
        UUID membershipId = UUID.randomUUID();

        when(authenticatedUserContext.getCurrentUserId())
                .thenThrow(new AuthenticationCredentialsNotFoundException(
                        "Not authenticated"
                ));

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> membershipService.acceptInvitation(membershipId)
        );

        verify(membershipRepository, never()).save(any());
        verify(membershipRepository, never()).findById(any());
    }
    @Test
    @DisplayName("Should deny suspending membership from another organization")
    void test_23() {
        UUID membershipId = UUID.randomUUID();
        
        UUID currentOrganizationId = UUID.randomUUID();

        OrganizationMembership membership = mock(OrganizationMembership.class);

        when(membershipRepository.findByIdAndOrganization_Id(membershipId, currentOrganizationId))
                .thenReturn(Optional.empty());

        TenantContext.setOrganizationId(currentOrganizationId);

        try {
            assertThrows(
                    OrganizationMembershipNotFoundException.class,
                    () -> membershipService.suspend(membershipId)
            );

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

            verify(membership, never()).suspend();
            verify(membershipRepository, never()).save(any());
        } finally {
            TenantContext.clear();
        }
    }
    @Test
    @DisplayName("Should deny suspending membership without permission")
    void test_24() {
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        OrganizationMembership membership = mock(OrganizationMembership.class);

        TenantContext.setOrganizationId(organizationId);

        doThrow(new AccessDeniedException("Access denied"))
                .when(currentUserAuthorizationService)
                .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

        try {
            assertThrows(
                    AccessDeniedException.class,
                    () -> membershipService.suspend(membershipId)
            );

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

            verify(membership, never()).suspend();
            verify(membershipRepository, never()).save(any());
        } finally {
            TenantContext.clear();
        }
    }
    @Test
    @DisplayName("Should deny reactivating membership from another organization")
    void test_25() {
        UUID membershipId = UUID.randomUUID();
        
        UUID currentOrganizationId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findByIdAndOrganization_Id(membershipId, currentOrganizationId))
                .thenReturn(Optional.empty());

        TenantContext.setOrganizationId(currentOrganizationId);

        try {
            assertThrows(
                    OrganizationMembershipNotFoundException.class,
                    () -> membershipService.reactivate(membershipId)
            );

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

            verify(membership, never()).reactivate();
            verify(membershipRepository, never()).save(any());
        } finally {
            TenantContext.clear();
        }
    }
    @Test
    @DisplayName("Should deny reactivating membership without permission")
    void test_26() {
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        TenantContext.setOrganizationId(organizationId);

        doThrow(new AccessDeniedException("Permission denied"))
                .when(currentUserAuthorizationService)
                .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

        try {
            assertThrows(
                    AccessDeniedException.class,
                    () -> membershipService.reactivate(membershipId)
            );

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");
            verify(membership, never()).reactivate();
            verify(membershipRepository, never()).save(any());
        } finally {
            TenantContext.clear();
        }
    }
    @Test
    @DisplayName("Should deny removing membership from another organization")
    void test_27() {
        UUID membershipId = UUID.randomUUID();
        
        UUID currentOrganizationId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findByIdAndOrganization_Id(membershipId, currentOrganizationId))
                .thenReturn(Optional.empty());
        

        TenantContext.setOrganizationId(currentOrganizationId);

        try {
            assertThrows(
                    OrganizationMembershipNotFoundException.class,
                    () -> membershipService.remove(membershipId)
            );

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

            verify(membership, never()).remove();
            verify(membershipRepository, never()).save(any());
        } finally {
            TenantContext.clear();
        }
    }
    @Test
    @DisplayName("Should deny removing membership without permission")
    void test_28() {
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        TenantContext.setOrganizationId(organizationId);

        doThrow(new AccessDeniedException("Permission denied"))
                .when(currentUserAuthorizationService)
                .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

        try {
            assertThrows(
                    AccessDeniedException.class,
                    () -> membershipService.remove(membershipId)
            );

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");
            verify(membership, never()).remove();
            verify(membershipRepository, never()).save(any());
        } finally {
            TenantContext.clear();
        }
    }
    @Test
    @DisplayName("Should deny finding membership when organization differs from current tenant")
    void test_29() {
        UUID organizationId = UUID.randomUUID();
        UUID currentOrganizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        TenantContext.setOrganizationId(currentOrganizationId);

        try {
            assertThrows(
                    AccessDeniedException.class,
                    () -> membershipService.findByOrganizationAndUser(
                            organizationId,
                            userId
                    )
            );

            verifyNoInteractions(membershipRepository);
            verifyNoInteractions(currentUserAuthorizationService);
        } finally {
            TenantContext.clear();
        }
    }
    @Test
    @DisplayName("Should deny listing memberships when organization differs from current tenant")
    void test_30() {
        UUID organizationId = UUID.randomUUID();
        UUID currentOrganizationId = UUID.randomUUID();

        Pageable pageable = PageRequest.of(0, 10);

        TenantContext.setOrganizationId(currentOrganizationId);

        try {
            assertThrows(
                    AccessDeniedException.class,
                    () -> membershipService.findAllByOrganization(
                            organizationId,
                            pageable
                    )
            );

            verifyNoInteractions(membershipRepository);
            verifyNoInteractions(currentUserAuthorizationService);
        } finally {
            TenantContext.clear();
        }
    }
    @Test
    @DisplayName("Should deny listing memberships by status when organization differs from current tenant")
    void test_31() {
        UUID organizationId = UUID.randomUUID();
        UUID currentOrganizationId = UUID.randomUUID();

        MembershipStatus status = MembershipStatus.ACTIVE;
        Pageable pageable = PageRequest.of(0, 10);

        TenantContext.setOrganizationId(currentOrganizationId);

        try {
            assertThrows(
                    AccessDeniedException.class,
                    () -> membershipService.findAllByOrganizationAndStatus(
                            organizationId,
                            status,
                            pageable
                    )
            );

            verifyNoInteractions(membershipRepository);
            verifyNoInteractions(currentUserAuthorizationService);
        } finally {
            TenantContext.clear();
        }
    }
    @Test
    @DisplayName("Should find another user's memberships within current organization when authorized")
    void test_32() {
        UUID currentUserId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        Pageable pageable = PageRequest.of(0, 10);

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        Page<OrganizationMembership> expectedPage =
                new PageImpl<>(List.of(membership), pageable, 1);

        when(authenticatedUserContext.getCurrentUserId())
                .thenReturn(currentUserId);

        when(membershipRepository.findAllByOrganization_IdAndUser_Id(
                organizationId,
                targetUserId,
                pageable
        )).thenReturn(expectedPage);

        TenantContext.setOrganizationId(organizationId);

        try {
            Page<OrganizationMembership> result =
                    membershipService.findAllByUser(targetUserId, pageable);

            assertSame(expectedPage, result);
            assertEquals(1, result.getTotalElements());

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

            verify(membershipRepository)
                    .findAllByOrganization_IdAndUser_Id(
                            organizationId,
                            targetUserId,
                            pageable
                    );

            verify(membershipRepository, never())
                    .findAllByUser_Id(any(UUID.class), any(Pageable.class));
        } finally {
            TenantContext.clear();
        }
    }
    @Test
    @DisplayName("Should deny finding another user's memberships without organization context")
    void test_33() {
        UUID currentUserId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        when(authenticatedUserContext.getCurrentUserId())
                .thenReturn(currentUserId);

        assertThrows(
                AccessDeniedException.class,
                () -> membershipService.findAllByUser(
                        targetUserId,
                        PageRequest.of(0, 10)
                )
        );

        verifyNoInteractions(membershipRepository);
        verifyNoInteractions(currentUserAuthorizationService);
    }
    @Test
    @DisplayName("Should deny finding another user's memberships without permission")
    void test_34() {
        UUID currentUserId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        TenantContext.setOrganizationId(organizationId);

        when(authenticatedUserContext.getCurrentUserId())
                .thenReturn(currentUserId);

        doThrow(new AccessDeniedException("Insufficient permission"))
                .when(currentUserAuthorizationService)
                .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

        try {
            assertThrows(
                    AccessDeniedException.class,
                    () -> membershipService.findAllByUser(
                            targetUserId,
                            PageRequest.of(0, 10)
                    )
            );

            verify(currentUserAuthorizationService)
                    .requirePermission("ORGANIZATION_MEMBERS_MANAGE");

            verifyNoInteractions(membershipRepository);
        } finally {
            TenantContext.clear();
        }
    }
}
