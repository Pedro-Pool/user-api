package com.user.tenant.service;


import com.user.tenant.entity.Organization;
import com.user.tenant.entity.OrganizationRole;
import com.user.tenant.exception.OrganizationRoleAlreadyExistsException;
import com.user.tenant.exception.OrganizationRoleNotFoundException;
import com.user.tenant.repository.OrganizationRoleRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

import static com.user.tenant.entity.OrganizationRole.normalizedCode;

@Service
public class OrganizationRoleService {

    private final OrganizationRoleRepository organizationRoleRepository;

    public OrganizationRoleService(OrganizationRoleRepository organizationRoleRepository) {
        this.organizationRoleRepository = Objects.requireNonNull(organizationRoleRepository
                , "OrganizationRoleRepository is required");
    }

    @Transactional
    public OrganizationRole create(Organization organization, String code, String name, String description){
        Objects.requireNonNull(organization,"Organization is required");

        UUID organizationId = Objects.requireNonNull(organization.getId(),"Organization must be persisted");

        OrganizationRole role = new OrganizationRole(
                organization,
                code,
                name,
                description
        );

        if (organizationRoleRepository.existsByOrganization_IdAndCode(organizationId, role.getCode())){
            throw new OrganizationRoleAlreadyExistsException(organizationId, role.getCode());
        }

        return organizationRoleRepository.save(role);
    }

    @Transactional(readOnly = true)
    public OrganizationRole findById(UUID roleId){
        Objects.requireNonNull(roleId,"Organization role ID is required");

        return organizationRoleRepository.findById(roleId)
                .orElseThrow(() -> new OrganizationRoleNotFoundException(roleId));
    }

    @Transactional(readOnly = true)
    public OrganizationRole findByOrganizationAndCode(UUID organizationId, String code){
        Objects.requireNonNull(organizationId,"Organization ID is required");

        String normalizedCode = normalizedCode(code);

        return organizationRoleRepository.findByOrganization_IdAndCode(organizationId, normalizedCode)
                .orElseThrow(() -> new OrganizationRoleNotFoundException(organizationId, normalizedCode));
    }

    @Transactional(readOnly = true)
    public Page<OrganizationRole> findAllByOrganization(UUID organizationId, Pageable pageable){
        Objects.requireNonNull(organizationId,"Organization ID is required");
        Objects.requireNonNull(pageable,"Pageable is required");

        return organizationRoleRepository.findAllByOrganization_Id(organizationId, pageable);
    }

    @Transactional(readOnly = true)
    public Page<OrganizationRole> findAllByOrganizationAndSystemRole(
            UUID organizationId,
            boolean systemRole,
            Pageable pageable){
        Objects.requireNonNull(organizationId,"Organization ID is required");
        Objects.requireNonNull(pageable,"Pageable is required");

        return organizationRoleRepository.findAllByOrganization_IdAndSystemRole(organizationId, systemRole, pageable);
    }

    @Transactional
    public OrganizationRole updateName(UUID roleId, String name){
        OrganizationRole role = findById(roleId);
        role.updateName(name);

        return organizationRoleRepository.save(role);
    }

    @Transactional
    public OrganizationRole updateDescription(UUID roleId, String description){
        OrganizationRole role = findById(roleId);
        role.updateDescription(description);

        return organizationRoleRepository.save(role);
    }
}
