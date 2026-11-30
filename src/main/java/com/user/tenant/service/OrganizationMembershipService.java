package com.user.tenant.service;

import com.user.identity.entity.User;
import com.user.tenant.entity.Organization;
import com.user.tenant.entity.OrganizationMembership;
import com.user.tenant.enums.MembershipStatus;
import com.user.tenant.exception.OrganizationMembershipAlreadyExistsException;
import com.user.tenant.exception.OrganizationMembershipNotFoundException;
import com.user.tenant.repository.OrganizationMembershipRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
public class OrganizationMembershipService {

    private final OrganizationMembershipRepository membershipRepository;

    public OrganizationMembershipService(OrganizationMembershipRepository membershipRepository) {
        this.membershipRepository = Objects.requireNonNull(membershipRepository,
                "Organization membership repository is required");
    }

    @Transactional
    public OrganizationMembership create(Organization organization, User user, User invitedBy){
        Objects.requireNonNull(organization, "Organization is required");
        Objects.requireNonNull(user, "User is required");

        UUID organizationId = Objects.requireNonNull(organization.getId(), "Organization must be persist");
        UUID userId = Objects.requireNonNull(user.getId(), "User must be persist");

        return membershipRepository
                .findByOrganization_IdAndUser_Id(organizationId, userId)
                .map(existingMembership -> {
                    if (existingMembership.getStatus() == MembershipStatus.REMOVED){
                        existingMembership.inviteAgain(invitedBy);

                        return membershipRepository.save(existingMembership);
                    }
                    throw new OrganizationMembershipAlreadyExistsException(organizationId, userId);
                })
                .orElseGet(() -> membershipRepository.save(
                        new OrganizationMembership(
                                organization,
                                user,
                                invitedBy
                        )
                ));
    }

    @Transactional(readOnly = true)
    public OrganizationMembership findById(UUID membershipId){
        Objects.requireNonNull(membershipId, "Membership ID is required");

        return membershipRepository.findById(membershipId)
                .orElseThrow(() -> new OrganizationMembershipNotFoundException(membershipId));
    }

    @Transactional(readOnly = true)
    public OrganizationMembership findByOrganizationAndUser(UUID organizationId, UUID userId){
        Objects.requireNonNull(organizationId, "Organization ID is required");
        Objects.requireNonNull(userId, "User ID is required");

        return membershipRepository
                .findByOrganization_IdAndUser_Id(organizationId, userId)
                .orElseThrow(() -> new OrganizationMembershipNotFoundException(organizationId, userId));
    }

    @Transactional(readOnly = true)
    public Page<OrganizationMembership> findAllByOrganization(UUID organizationId, Pageable pageable){
        Objects.requireNonNull(organizationId, "Organization ID is required");
        Objects.requireNonNull(pageable, "Pageable is required");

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

        return membershipRepository
                .findAllByOrganization_IdAndStatus(organizationId, status, pageable);
    }

    @Transactional(readOnly = true)
    public Page<OrganizationMembership> findAllByUser(UUID userId, Pageable pageable){
        Objects.requireNonNull(userId, "User ID is required");
        Objects.requireNonNull(pageable, "Pageable is required");

        return membershipRepository
                .findAllByUser_Id(userId, pageable);
    }

    @Transactional
    public OrganizationMembership acceptInvitation(UUID membershipId){
        OrganizationMembership membership = findById(membershipId);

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
}
