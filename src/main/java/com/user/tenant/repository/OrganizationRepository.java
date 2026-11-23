package com.user.tenant.repository;

import com.user.tenant.entity.Organization;
import com.user.tenant.enums.OrganizationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OrganizationRepository extends JpaRepository<Organization, UUID> {

    Optional<Organization> findBySlug(String slug);

    boolean existsBySlug(String slug);

    Page<Organization> findAllByStatus(OrganizationStatus status, Pageable pageable);

    Page<Organization> findAllBy(Pageable pageable);
}
