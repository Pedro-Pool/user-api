package com.user.tenant.service;


import com.user.tenant.entity.Organization;
import com.user.tenant.enums.OrganizationStatus;
import com.user.tenant.exception.OrganizationNotFoundException;
import com.user.tenant.exception.OrganizationSlugAlreadyExistsException;
import com.user.tenant.repository.OrganizationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.util.Objects;
import java.util.UUID;

import static com.user.tenant.entity.Organization.normalizeSlug;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;

    public OrganizationService(OrganizationRepository organizationRepository) {
        this.organizationRepository =
                Objects.requireNonNull(organizationRepository, "Organization repository is required");
    }

    @Transactional
    public Organization create(String name, String slug){
        Organization organization = new Organization(name, slug);

        if (organizationRepository.existsBySlug(organization.getSlug())){
            throw new OrganizationSlugAlreadyExistsException(organization.getSlug());
        }

        return organizationRepository.save(organization);
    }

    @Transactional(readOnly = true)
    public Organization findById(UUID organizationId){
        Objects.requireNonNull(organizationId, "Organization ID is required");

        return organizationRepository.findById(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
    }

    @Transactional(readOnly = true)
    public Organization findBySlug(String slug){

        String normalizedSlug = normalizeSlug(slug);

        return organizationRepository.findBySlug(normalizedSlug)
                .orElseThrow(() -> new OrganizationNotFoundException(normalizedSlug));
    }

    @Transactional(readOnly = true)
    public Page<Organization> findAll(Pageable pageable){
        Objects.requireNonNull(pageable, "Pageable is required");

        return organizationRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Page<Organization> findAllByStatus(OrganizationStatus status, Pageable pageable){

        Objects.requireNonNull(status, "Status is required");
        Objects.requireNonNull(pageable, "Pageable is required");

        return organizationRepository.findAllByStatus(status, pageable);
    }

    @Transactional
    public Organization update(UUID organizationId, String name, String slug){
        Organization organization = findById(organizationId);

        String normalizedSlug = normalizeSlug(slug);

        if (organizationRepository.existsBySlug(normalizedSlug)
        && !normalizedSlug.equals(organization.getSlug())){
            throw new OrganizationSlugAlreadyExistsException(normalizedSlug);
        }

        organization.updateName(name);
        organization.updateSlug(normalizedSlug);

        return organizationRepository.save(organization);
    }

    @Transactional
    public Organization changeStatus(UUID organizationId, OrganizationStatus status){
        Organization organization = findById(organizationId);

        organization.changeStatus(status);

        return organizationRepository.save(organization);
    }
}
