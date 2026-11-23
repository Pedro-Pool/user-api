
package com.user.tenant.repository;

import com.user.tenant.entity.MembershipRole;
import com.user.tenant.entity.MembershipRoleId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface MembershipRoleRepository extends JpaRepository<MembershipRole, MembershipRoleId> {

    Page<MembershipRole> findAllByOrganizationMembership_Id(
            UUID membershipId,
            Pageable pageable
    );

    Page<MembershipRole> findAllByOrganizationRole_Id(
            UUID roleId,
            Pageable pageable
    );

    Optional<MembershipRole> findByOrganizationMembership_IdAndOrganizationRole_Id(
            UUID membershipId,
            UUID roleId
    );

    boolean existsByOrganizationMembership_IdAndOrganizationRole_Id(
            UUID membershipId,
            UUID roleId
    );

    Page<MembershipRole> findAllByOrganizationMembership_IdAndExpiresAtIsNull(
            UUID membershipId,
            Pageable pageable
    );
}
