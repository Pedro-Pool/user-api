package com.user.tenant.repository;

import com.user.tenant.entity.OrganizationRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OrganizationRoleRepository extends JpaRepository<OrganizationRole, UUID> {

    Page<OrganizationRole> findAllByOrganization_Id(UUID organizationId, Pageable pageable);

    Optional<OrganizationRole> findByOrganization_IdAndCode(UUID organizationId, String code);

    boolean existsByOrganization_IdAndCode(UUID organizationId, String code);

    Page<OrganizationRole> findAllByOrganization_IdAndSystemRole(
            UUID organizationId,
            boolean systemRole,
            Pageable pageable);
}
