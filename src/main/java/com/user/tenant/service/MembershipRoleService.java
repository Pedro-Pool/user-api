package com.user.tenant.service;


import com.user.identity.entity.User;
import com.user.tenant.entity.MembershipRole;
import com.user.tenant.entity.MembershipRoleId;
import com.user.tenant.entity.OrganizationMembership;
import com.user.tenant.entity.OrganizationRole;
import com.user.tenant.enums.MembershipStatus;
import com.user.tenant.exception.*;
import com.user.tenant.repository.MembershipRoleRepository;
import com.user.tenant.repository.OrganizationMembershipRepository;
import com.user.tenant.repository.OrganizationRoleRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class MembershipRoleService {

    private final MembershipRoleRepository membershipRoleRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final OrganizationRoleRepository roleRepository;

    public MembershipRoleService(
            MembershipRoleRepository membershipRoleRepository,
            OrganizationMembershipRepository membershipRepository,
            OrganizationRoleRepository roleRepository) {

        this.membershipRoleRepository = Objects.requireNonNull(membershipRoleRepository,
                "MembershipRoleRepository is required");

        this.membershipRepository = Objects.requireNonNull(membershipRepository,
                "OrganizationMembershipRepository is required");

        this.roleRepository = Objects.requireNonNull(roleRepository,
                "OrganizationRoleRepository is required");
    }

    @Transactional
    public MembershipRole assignRole(UUID membershipId, UUID roleId, User assignedBy, Instant expiresAt){
        Objects.requireNonNull(membershipId, "Membership ID is required");
        Objects.requireNonNull(roleId, "Role ID is required");

        OrganizationMembership membership = membershipRepository.findById(membershipId)
                .orElseThrow(() -> new OrganizationMembershipNotFoundException(membershipId));

        OrganizationRole role = roleRepository.findById(roleId)
                .orElseThrow(() -> new OrganizationRoleNotFoundException(roleId));

        if (membership.getStatus() != MembershipStatus.ACTIVE){
            throw new OrganizationMembershipNotActiveException(membership.getStatus());
        }

        UUID membershipOrganizationId = Objects.requireNonNull(
                membership.getOrganization().getId(),
                "Membership organization ID is required");

        UUID roleOrganizationId = Objects.requireNonNull(
                role.getOrganization().getId(),
                "Role organization ID is required");

        if (!membershipOrganizationId.equals(roleOrganizationId)) {
            throw new IllegalArgumentException(
                    "Membership and role must belong to the same organization");
        }

        if (membershipRoleRepository.existsByOrganizationMembership_IdAndOrganizationRole_Id(membershipId, roleId)){
            throw new MembershipRoleAlreadyExistsException(membershipId, roleId);
        }

        MembershipRole membershipRole = new MembershipRole(
                membership, role, assignedBy, expiresAt
        );

        return membershipRoleRepository.save(membershipRole);
    }

    @Transactional(readOnly = true)
    public MembershipRole findById(MembershipRoleId id){
        Objects.requireNonNull(id, "MembershipRole ID is required");

        return membershipRoleRepository.findById(id)
                .orElseThrow(() -> new MembershipRoleNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public MembershipRole findByMembershipAndRole(UUID membershipId, UUID roleId){
        Objects.requireNonNull(membershipId, "Membership ID is required");
        Objects.requireNonNull(roleId, "Role ID is required");

        return membershipRoleRepository.findByOrganizationMembership_IdAndOrganizationRole_Id(membershipId, roleId)
                .orElseThrow(() -> new MembershipRoleNotFoundException(membershipId, roleId));
    }

    @Transactional(readOnly = true)
    public Page<MembershipRole> findAllByMembership(UUID membershipId, Pageable pageable){
        Objects.requireNonNull(membershipId, "Membership ID is required");
        Objects.requireNonNull(pageable, "Pageable is required");

        return membershipRoleRepository.findAllByOrganizationMembership_Id(membershipId, pageable);
    }

    @Transactional(readOnly = true)
    public Page<MembershipRole> findAllByRole(UUID roleId, Pageable pageable){
        Objects.requireNonNull(roleId, "Role ID is required");
        Objects.requireNonNull(pageable, "Pageable is required");

        return membershipRoleRepository.findAllByOrganizationRole_Id(roleId, pageable);
    }

    @Transactional(readOnly = true)
    public Page<MembershipRole> findAllWithoutExpirationByMembership(UUID membershipId, Pageable pageable){
        Objects.requireNonNull(membershipId, "Membership ID is required");
        Objects.requireNonNull(pageable, "Pageable is required");

        return membershipRoleRepository.findAllByOrganizationMembership_IdAndExpiresAtIsNull(membershipId, pageable);
    }

    @Transactional
    public void revokeRole(UUID membershipId, UUID roleId){
        Objects.requireNonNull(membershipId, "Membership ID is required");
        Objects.requireNonNull(roleId, "Role ID is required");

        MembershipRole membershipRole = findByMembershipAndRole(membershipId, roleId);

        membershipRoleRepository.delete(membershipRole);
    }
}
