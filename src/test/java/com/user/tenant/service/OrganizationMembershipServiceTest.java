package com.user.tenant.service;

import com.user.identity.entity.User;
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

    @InjectMocks
    private OrganizationMembershipService membershipService;

    private Organization organization;
    private User user;
    private User invitedBy;

    @BeforeEach
    void setUp() {
        organization = mock(Organization.class);
        user = mock(User.class);
        invitedBy = mock(User.class);
    }

    @Test
    @DisplayName("Should create membership when it does not exist")
    void test_01() {
        when(organization.getId()).thenReturn(UUID.randomUUID());
        when(user.getId()).thenReturn(UUID.randomUUID());
        
        when(membershipRepository.findByOrganization_IdAndUser_Id(
                organization.getId(),
                user.getId()
        )).thenReturn(Optional.empty());

        OrganizationMembership savedMembership =
                mock(OrganizationMembership.class);

        when(membershipRepository.save(any(OrganizationMembership.class)))
                .thenReturn(savedMembership);

        
        OrganizationMembership result =
                membershipService.create(organization, user, invitedBy);

        
        assertSame(savedMembership, result);

        verify(membershipRepository).findByOrganization_IdAndUser_Id(
                organization.getId(),
                user.getId()
        );

        verify(membershipRepository).save(any(OrganizationMembership.class));
    }

    @Test
    @DisplayName("Should throw exception when membership already exists as pending")
    void test_02() {
        when(organization.getId()).thenReturn(UUID.randomUUID());
        when(user.getId()).thenReturn(UUID.randomUUID());

        OrganizationMembership existingMembership =
                mock(OrganizationMembership.class);

        when(existingMembership.getStatus())
                .thenReturn(MembershipStatus.PENDING);

        when(membershipRepository.findByOrganization_IdAndUser_Id(
                organization.getId(),
                user.getId()
        )).thenReturn(Optional.of(existingMembership));

        assertThrows(
                OrganizationMembershipAlreadyExistsException.class,
                () -> membershipService.create(organization, user, invitedBy)
        );

        verify(membershipRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw exception when membership already exists as active")
    void test_03() {
        when(organization.getId()).thenReturn(UUID.randomUUID());
        when(user.getId()).thenReturn(UUID.randomUUID());
        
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
                () -> membershipService.create(organization, user, invitedBy)
        );

        verify(membershipRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw exception when membership already exists as suspended")
    void test_04() {
        when(organization.getId()).thenReturn(UUID.randomUUID());
        when(user.getId()).thenReturn(UUID.randomUUID());
        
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
                () -> membershipService.create(organization, user, invitedBy)
        );

        verify(membershipRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should invite again when membership was removed")
    void test_05() {
        when(organization.getId()).thenReturn(UUID.randomUUID());
        when(user.getId()).thenReturn(UUID.randomUUID());
        
        OrganizationMembership existingMembership =
                mock(OrganizationMembership.class);

        when(existingMembership.getStatus())
                .thenReturn(MembershipStatus.REMOVED);

        when(membershipRepository.findByOrganization_IdAndUser_Id(
                organization.getId(),
                user.getId()
        )).thenReturn(Optional.of(existingMembership));

        when(membershipRepository.save(existingMembership))
                .thenReturn(existingMembership);

        
        OrganizationMembership result =
                membershipService.create(organization, user, invitedBy);

        
        assertSame(existingMembership, result);

        verify(existingMembership).inviteAgain(invitedBy);
        verify(membershipRepository).save(existingMembership);
    }

    @Test
    @DisplayName("Should find membership by id")
    void test_06() {
        
        UUID membershipId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        
        OrganizationMembership result =
                membershipService.findById(membershipId);

        
        assertSame(membership, result);

        verify(membershipRepository).findById(membershipId);
    }

    @Test
    @DisplayName("Should throw exception when membership id does not exist")
    void test_07() {
        
        UUID membershipId = UUID.randomUUID();

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.empty());

        
        assertThrows(
                OrganizationMembershipNotFoundException.class,
                () -> membershipService.findById(membershipId)
        );

        verify(membershipRepository).findById(membershipId);
    }

    @Test
    @DisplayName("Should find membership by organization and user")
    void test_08() {
        
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findByOrganization_IdAndUser_Id(
                organizationId,
                userId
        )).thenReturn(Optional.of(membership));

        
        OrganizationMembership result =
                membershipService.findByOrganizationAndUser(
                        organizationId,
                        userId
                );

        
        assertSame(membership, result);

        verify(membershipRepository)
                .findByOrganization_IdAndUser_Id(organizationId, userId);
    }

    @Test
    @DisplayName("Should throw exception when membership does not exist for organization and user")
    void test_09() {
        
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(membershipRepository.findByOrganization_IdAndUser_Id(
                organizationId,
                userId
        )).thenReturn(Optional.empty());

        
        assertThrows(
                OrganizationMembershipNotFoundException.class,
                () -> membershipService.findByOrganizationAndUser(
                        organizationId,
                        userId
                )
        );

        verify(membershipRepository)
                .findByOrganization_IdAndUser_Id(organizationId, userId);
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
                organizationId,
                pageable
        )).thenReturn(expectedPage);

        
        Page<OrganizationMembership> result =
                membershipService.findAllByOrganization(
                        organizationId,
                        pageable
                );

        
        assertSame(expectedPage, result);
        assertEquals(1, result.getTotalElements());

        verify(membershipRepository)
                .findAllByOrganization_Id(organizationId, pageable);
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
                organizationId,
                status,
                pageable
        )).thenReturn(expectedPage);

        
        Page<OrganizationMembership> result =
                membershipService.findAllByOrganizationAndStatus(
                        organizationId,
                        status,
                        pageable
                );

        
        assertSame(expectedPage, result);
        assertEquals(1, result.getTotalElements());

        verify(membershipRepository)
                .findAllByOrganization_IdAndStatus(
                        organizationId,
                        status,
                        pageable
                );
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
    }

    @Test
    @DisplayName("Should accept membership invitation")
    void test_13() {
        UUID membershipId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(membershipRepository.save(membership))
                .thenReturn(membership);

        OrganizationMembership result =
                membershipService.acceptInvitation(membershipId);

        assertSame(membership, result);

        verify(membership).acceptInvitation();
        verify(membershipRepository).save(membership);
    }

    @Test
    @DisplayName("Should suspend active membership")
    void test_14() {
        UUID membershipId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(membershipRepository.save(membership))
                .thenReturn(membership);

        OrganizationMembership result =
                membershipService.suspend(membershipId);

        assertSame(membership, result);

        verify(membership).suspend();
        verify(membershipRepository).save(membership);
    }

    @Test
    @DisplayName("Should reactivate suspended membership")
    void test_15() {
        UUID membershipId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(membershipRepository.save(membership))
                .thenReturn(membership);

        OrganizationMembership result =
                membershipService.reactivate(membershipId);

        assertSame(membership, result);

        verify(membership).reactivate();
        verify(membershipRepository).save(membership);
    }

    @Test
    @DisplayName("Should remove membership")
    void test_16() {
        UUID membershipId = UUID.randomUUID();

        OrganizationMembership membership =
                mock(OrganizationMembership.class);

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        when(membershipRepository.save(membership))
                .thenReturn(membership);

        OrganizationMembership result =
                membershipService.remove(membershipId);

        assertSame(membership, result);

        verify(membership).remove();
        verify(membershipRepository).save(membership);
    }

    @Test
    @DisplayName("Should reject null arguments when creating membership")
    void test_17() {
        assertAll(
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.create(null, user, invitedBy)
                ),
                () -> assertThrows(
                        NullPointerException.class,
                        () -> membershipService.create(organization, null, invitedBy)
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
                () -> membershipService.create(organization, user, invitedBy)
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
                () -> membershipService.create(organization, user, invitedBy)
        );

        verify(organization).getId();
        verify(user).getId();
        verifyNoInteractions(membershipRepository);
    }

}
