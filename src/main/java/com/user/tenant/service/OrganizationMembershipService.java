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
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
public class OrganizationMembershipService {

    private static final String ORGANIZATION_MEMBERS_MANAGE = "ORGANIZATION_MEMBERS_MANAGE";

    private final OrganizationMembershipRepository membershipRepository;
    private final AuthenticatedUserContext authenticatedUserContext;
    private final CurrentUserAuthorizationService currentUserAuthorizationService;
    private final UserRepository userRepository;

    public OrganizationMembershipService(
            OrganizationMembershipRepository membershipRepository,
            AuthenticatedUserContext authenticatedUserContext,
            CurrentUserAuthorizationService currentUserAuthorizationService,
            UserRepository userRepository) {

        this.membershipRepository = Objects.requireNonNull(membershipRepository,
                "Organization membership repository is required");

        this.authenticatedUserContext = Objects.requireNonNull(authenticatedUserContext,
                "Authenticated user context is required");

        this.currentUserAuthorizationService = Objects.requireNonNull(currentUserAuthorizationService,
                "CurrentUserAuthorizationService is required");

        this.userRepository = Objects.requireNonNull(userRepository,
                "UserRepository is required");
    }

    @Transactional
    public OrganizationMembership create(Organization organization, User user){
        Objects.requireNonNull(organization, "Organization is required");
        Objects.requireNonNull(user, "User is required");

        UUID organizationId = Objects.requireNonNull(organization.getId(), "Organization must be persist");
        UUID userId = Objects.requireNonNull(user.getId(), "User must be persist");

        requiredCurrentOrganization(organizationId);

        User targetUser = userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new EntityNotFoundException("Target not found"));

        UUID currentUserId = authenticatedUserContext.getCurrentUserId();

        User currentUser = userRepository.findByIdAndDeletedAtIsNull(currentUserId)
                .orElseThrow(() -> new EntityNotFoundException("Authenticated user not found"));

        return membershipRepository
                .findByOrganization_IdAndUser_Id(organizationId, userId)
                .map(existingMembership -> {
                    if (existingMembership.getStatus() == MembershipStatus.REMOVED){
                        existingMembership.inviteAgain(currentUser);

                        return membershipRepository.save(existingMembership);
                    }
                    throw new OrganizationMembershipAlreadyExistsException(organizationId, userId);
                })
                .orElseGet(() -> membershipRepository.save(
                        new OrganizationMembership(
                                organization,
                                targetUser,
                                currentUser
                        )
                ));
    }

    @Transactional(readOnly = true)
    public OrganizationMembership findById(UUID membershipId){
        Objects.requireNonNull(membershipId, "Membership ID is required");

        UUID currentOrganizationId = TenantContext.getOrganizationId();

        if (currentOrganizationId == null){
            throw new AccessDeniedException(
                    "No organization context is available"
            );
        }

        currentUserAuthorizationService.requirePermission(ORGANIZATION_MEMBERS_MANAGE);

        return membershipRepository.findByIdAndOrganization_Id(membershipId, currentOrganizationId)
                .orElseThrow(() -> new OrganizationMembershipNotFoundException(membershipId));
    }

    @Transactional(readOnly = true)
    public OrganizationMembership findByOrganizationAndUser(UUID organizationId, UUID userId){
        Objects.requireNonNull(organizationId, "Organization ID is required");
        Objects.requireNonNull(userId, "User ID is required");

        requiredCurrentOrganization(organizationId);

        return membershipRepository
                .findByOrganization_IdAndUser_Id(organizationId, userId)
                .orElseThrow(() -> new OrganizationMembershipNotFoundException(organizationId, userId));
    }

    @Transactional(readOnly = true)
    public Page<OrganizationMembership> findAllByOrganization(UUID organizationId, Pageable pageable){
        Objects.requireNonNull(organizationId, "Organization ID is required");
        Objects.requireNonNull(pageable, "Pageable is required");

        requiredCurrentOrganization(organizationId);

        return membershipRepository
                .findAllByOrganization_Id(organizationId, pageable);
    }

    @Transactional(readOnly = true)
    public Page<OrganizationMembership> findAllByOrganizationAndStatus(
            UUID organizationId,
            MembershipStatus status,
            Pageable pageable){
        Objects.requireNonNull(organizationId, "Organization ID is required");
        Objects.requireNonNull(status, "Membership Status is required");
        Objects.requireNonNull(pageable, "Pageable is required");

        requiredCurrentOrganization(organizationId);

        return membershipRepository
                .findAllByOrganization_IdAndStatus(organizationId, status, pageable);
    }

    @Transactional(readOnly = true)
    public Page<OrganizationMembership> findAllByUser(UUID userId, Pageable pageable){
        Objects.requireNonNull(userId, "User ID is required");
        Objects.requireNonNull(pageable, "Pageable is required");

        UUID currentUserId = authenticatedUserContext.getCurrentUserId();

        if (userId.equals(currentUserId)){
            return membershipRepository.findAllByUser_Id(userId, pageable);
        }

        UUID currentOrganizationId = TenantContext.getOrganizationId();

        if (currentOrganizationId == null){
            throw new AccessDeniedException(
                    "Organization context is required to access another user's membership"
            );
        }

        requiredCurrentOrganization(currentOrganizationId);

        return membershipRepository
                .findAllByOrganization_IdAndUser_Id(currentOrganizationId, userId, pageable);
    }

    @Transactional
    public OrganizationMembership acceptInvitation(UUID membershipId){
        Objects.requireNonNull(membershipId, "membership ID is required");

        UUID currentUserId = authenticatedUserContext.getCurrentUserId();

        OrganizationMembership membership = membershipRepository.findByIdAndUser_Id(membershipId, currentUserId)
                .orElseThrow(() -> new OrganizationMembershipNotFoundException(membershipId));

        membership.acceptInvitation();

        return membershipRepository.save(membership);
    }

    @Transactional
    public OrganizationMembership suspend(UUID membershipId){
        OrganizationMembership membership = findById(membershipId);

        membership.suspend();

        return membershipRepository.save(membership);
    }

    @Transactional
    public OrganizationMembership reactivate(UUID membershipId){
        OrganizationMembership membership = findById(membershipId);

        membership.reactivate();

        return membershipRepository.save(membership);
    }

    @Transactional
    public OrganizationMembership remove(UUID membershipId){
        OrganizationMembership membership = findById(membershipId);

        membership.remove();

        return membershipRepository.save(membership);
    }

    private void requiredCurrentOrganization(UUID organizationId){
        UUID currentOrganizationId = TenantContext.getOrganizationId();

        if (currentOrganizationId == null){
            throw new AccessDeniedException("No organization context is available");
        }

        if (!organizationId.equals(currentOrganizationId)){
            throw new AccessDeniedException("Cannot access membership outside the current organization");
        }

        currentUserAuthorizationService.requirePermission(ORGANIZATION_MEMBERS_MANAGE);
    }
}
