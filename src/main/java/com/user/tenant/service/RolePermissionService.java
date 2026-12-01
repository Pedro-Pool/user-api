package com.user.tenant.service;


import com.user.identity.entity.User;
import com.user.tenant.entity.*;
import com.user.tenant.exception.OrganizationRoleNotFoundException;
import com.user.tenant.exception.PermissionNotFoundException;
import com.user.tenant.exception.RolePermissionAlreadyExistsException;
import com.user.tenant.exception.RolePermissionNotFoundException;
import com.user.tenant.repository.OrganizationRoleRepository;
import com.user.tenant.repository.PermissionRepository;
import com.user.tenant.repository.RolePermissionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
public class RolePermissionService {

    private final RolePermissionRepository rolePermissionRepository;
    private final OrganizationRoleRepository roleRepository;
    private final PermissionRepository permissionRepository;

    public RolePermissionService(
            RolePermissionRepository rolePermissionRepository,
            OrganizationRoleRepository roleRepository,
            PermissionRepository permissionRepository) {

        this.rolePermissionRepository = Objects.requireNonNull(rolePermissionRepository,
                "Role permission repository is required");
        this.roleRepository = Objects.requireNonNull(roleRepository,
                "Organization role repository is required");
        this.permissionRepository = Objects.requireNonNull(permissionRepository,
                "Permission repository is required");
    }

    @Transactional
    public RolePermission assignPermission(UUID organizationId, UUID roleId, UUID permissionId, User assignBy){
        Objects.requireNonNull(organizationId, "Organization ID is required");
        Objects.requireNonNull(roleId, "Role ID is required");
        Objects.requireNonNull(permissionId, "Permission ID is required");

        OrganizationRole role = roleRepository.findById(roleId)
                .orElseThrow(() -> new OrganizationRoleNotFoundException(roleId));

        Permission permission = permissionRepository.findById(permissionId)
                .orElseThrow(() -> new PermissionNotFoundException(permissionId));

        Organization roleOrganization = Objects.requireNonNull(role.getOrganization(),
                "Role Organization ID is required");

        UUID roleOrganizationId = Objects.requireNonNull(roleOrganization.getId(),
                "Role organization ID is required");

        if (!organizationId.equals(roleOrganizationId)){
            throw new IllegalArgumentException("Role does not belong to the specified organization");
        }
        if (rolePermissionRepository
                .existsByOrganization_IdAndOrganizationRole_IdAndPermission_Id(organizationId, roleId, permissionId)){
            throw new RolePermissionAlreadyExistsException(roleId, permissionId);
        }

        return rolePermissionRepository.save(new RolePermission(role, permission, assignBy));
    }

    @Transactional(readOnly = true)
    public RolePermission findById(RolePermissionId id){
        Objects.requireNonNull(id, "Role permission ID is required");

        return rolePermissionRepository.findById(id)
                .orElseThrow(() -> new RolePermissionNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public RolePermission findByOrganizationAndRoleAndPermission(UUID organizationId, UUID roleId, UUID permissionId){
        Objects.requireNonNull(organizationId, "Organization ID is required");
        Objects.requireNonNull(roleId, "Role ID is required");
        Objects.requireNonNull(permissionId, "Permission is required");

        return rolePermissionRepository
                .findByOrganization_IdAndOrganizationRole_IdAndPermission_Id(organizationId, roleId, permissionId)
                .orElseThrow(() -> new RolePermissionNotFoundException(organizationId, roleId, permissionId));
    }

    @Transactional(readOnly = true)
    public Page<RolePermission> findAllByOrganizationAndRole(UUID organizationId, UUID roleId, Pageable pageable){
        Objects.requireNonNull(organizationId, "Organization ID is required");
        Objects.requireNonNull(roleId, "Role ID is required");
        Objects.requireNonNull(pageable, "Pageable is required");

        return rolePermissionRepository.findAllByOrganization_IdAndOrganizationRole_Id(organizationId, roleId, pageable);
    }

    @Transactional(readOnly = true)
    public Page<RolePermission> findAllByOrganization(UUID organizationId, Pageable pageable){
        Objects.requireNonNull(organizationId, "Organization ID is required");
        Objects.requireNonNull(pageable, "Pageable is required");

        return rolePermissionRepository.findAllByOrganization_Id(organizationId, pageable);
    }

    @Transactional
    public void revokePermission(UUID organizationId, UUID roleId, UUID permissionId){
        RolePermission rolePermission = findByOrganizationAndRoleAndPermission(organizationId, roleId, permissionId);

        rolePermissionRepository.delete(rolePermission);
    }
}
