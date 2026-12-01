package com.user.tenant.repository;

import com.user.tenant.entity.RolePermission;
import com.user.tenant.entity.RolePermissionId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RolePermissionRepository extends JpaRepository<RolePermission, RolePermissionId> {

    Page<RolePermission> findAllByOrganization_IdAndOrganizationRole_Id(
            UUID organizationId,
            UUID roleId,
            Pageable pageable);

    Optional<RolePermission> findByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
            UUID organizationId,
            UUID roleId,
            UUID permissionId
    );

    boolean existsByOrganization_IdAndOrganizationRole_IdAndPermission_Id(
            UUID organizationId,
            UUID roleId,
            UUID permissionId
    );

    Page<RolePermission> findAllByOrganization_Id(UUID organizationId, Pageable pageable);

    Page<RolePermission> findAllByOrganizationRole_Id(UUID roleId, Pageable pageable);
}
