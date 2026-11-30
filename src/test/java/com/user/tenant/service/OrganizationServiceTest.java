package com.user.tenant.service;

import com.user.tenant.entity.Organization;
import com.user.tenant.enums.OrganizationStatus;
import com.user.tenant.exception.OrganizationNotFoundException;
import com.user.tenant.exception.OrganizationSlugAlreadyExistsException;
import com.user.tenant.repository.OrganizationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrganizationService Unit Tests")
class OrganizationServiceTest {

    @Mock
    private OrganizationRepository organizationRepository;

    @InjectMocks
    private OrganizationService organizationService;

    private Organization organization;

    @BeforeEach
    void setUp() {
        organization = new Organization(
                "My Company",
                "my-company"
        );
    }

    @Test
    @DisplayName("Should create organization successfully")
    void test_01() {
        when(organizationRepository.existsBySlug("my-company"))
                .thenReturn(false);

        when(organizationRepository.save(any(Organization.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Organization result = organizationService.create(
                "My Company",
                "my-company"
        );

        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo("My Company");
        assertThat(result.getSlug()).isEqualTo("my-company");
        assertThat(result.getStatus()).isEqualTo(OrganizationStatus.ACTIVE);

        verify(organizationRepository).existsBySlug("my-company");
        verify(organizationRepository).save(any(Organization.class));
    }
    @Test
    @DisplayName("Should find organization by ID and slug")
    void test_02() {
        UUID organizationId = UUID.randomUUID();

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(organizationRepository.findBySlug("my-company"))
                .thenReturn(Optional.of(organization));

        Organization resultById = organizationService.findById(organizationId);

        Organization resultBySlug = organizationService.findBySlug(
                "MY-COMPANY"
        );

        assertThat(resultById).isSameAs(organization);
        assertThat(resultBySlug).isSameAs(organization);

        verify(organizationRepository).findById(organizationId);
        verify(organizationRepository).findBySlug("my-company");
    }
    @Test
    @DisplayName("Should list organizations and filter by status")
    void test_03() {
        Pageable pageable = PageRequest.of(0, 10);

        Page<Organization> page = new PageImpl<>(
                List.of(organization),
                pageable,
                1
        );

        when(organizationRepository.findAll(pageable))
                .thenReturn(page);

        when(organizationRepository.findAllByStatus(
                OrganizationStatus.ACTIVE,
                pageable
        )).thenReturn(page);

        Page<Organization> result = organizationService.findAll(pageable);

        Page<Organization> resultByStatus =
                organizationService.findAllByStatus(
                        OrganizationStatus.ACTIVE,
                        pageable
                );

        assertThat(result.getContent()).containsExactly(organization);
        assertThat(result.getTotalElements()).isEqualTo(1);

        assertThat(resultByStatus.getContent()).containsExactly(organization);
        assertThat(resultByStatus.getTotalElements()).isEqualTo(1);

        verify(organizationRepository).findAll(pageable);
        verify(organizationRepository).findAllByStatus(
                OrganizationStatus.ACTIVE,
                pageable
        );
    }
    @Test
    @DisplayName("Should update organization successfully")
    void test_04() {
        UUID organizationId = UUID.randomUUID();

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(organizationRepository.existsBySlug("new-company"))
                .thenReturn(false);

        when(organizationRepository.save(any(Organization.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Organization result = organizationService.update(
                organizationId,
                "New Company",
                "new-company"
        );

        assertThat(result.getId()).isNull();
        assertThat(result.getName()).isEqualTo("New Company");
        assertThat(result.getSlug()).isEqualTo("new-company");

        verify(organizationRepository).findById(organizationId);
        verify(organizationRepository).existsBySlug("new-company");
        verify(organizationRepository).save(organization);
    }
    @Test
    @DisplayName("Should change organization status successfully")
    void test_05() {
        UUID organizationId = UUID.randomUUID();

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(organizationRepository.save(any(Organization.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Organization result = organizationService.changeStatus(
                organizationId,
                OrganizationStatus.SUSPENDED
        );

        assertThat(result.getStatus()).isEqualTo(OrganizationStatus.SUSPENDED);

        verify(organizationRepository).findById(organizationId);
        verify(organizationRepository).save(organization);
    }
    @Test
    @DisplayName("Should reject duplicate slug and missing organization")
    void test_06() {
        when(organizationRepository.existsBySlug("my-company"))
                .thenReturn(true);

        assertThatThrownBy(() -> organizationService.create(
                "My Company",
                "my-company"
        ))
                .isInstanceOf(OrganizationSlugAlreadyExistsException.class);

        UUID organizationId = UUID.randomUUID();

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> organizationService.findById(organizationId))
                .isInstanceOf(OrganizationNotFoundException.class);

        when(organizationRepository.findBySlug("company-nonexistent"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> organizationService.findBySlug(
                "company-nonexistent"
        ))
                .isInstanceOf(OrganizationNotFoundException.class);

        verify(organizationRepository).existsBySlug("my-company");
        verify(organizationRepository).findById(organizationId);
        verify(organizationRepository).findBySlug("company-nonexistent");

        verify(organizationRepository, never()).save(any(Organization.class));
    }
    @Test
    @DisplayName("Should reject organization creation when slug already exists")
    void test_07() {
        when(organizationRepository.existsBySlug("my-company"))
                .thenReturn(true);

        assertThatThrownBy(() -> organizationService.create(
                "My Company",
                "my-company"
        ))
                .isInstanceOf(OrganizationSlugAlreadyExistsException.class);

        verify(organizationRepository).existsBySlug("my-company");
        verify(organizationRepository, never()).save(any(Organization.class));
    }
    @Test
    @DisplayName("Should reject organization update when slug belongs to another organization")
    void test_08() {
        UUID organizationId = UUID.randomUUID();

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(organizationRepository.existsBySlug("other-company"))
                .thenReturn(true);

        assertThatThrownBy(() -> organizationService.update(
                organizationId,
                "My Company Updated",
                "other-company"
        ))
                .isInstanceOf(OrganizationSlugAlreadyExistsException.class);

        assertThat(organization.getName()).isEqualTo("My Company");
        assertThat(organization.getSlug()).isEqualTo("my-company");

        verify(organizationRepository).findById(organizationId);
        verify(organizationRepository).existsBySlug("other-company");
        verify(organizationRepository, never()).save(any(Organization.class));
    }
    @Test
    @DisplayName("Should allow organization update while keeping its own slug")
    void test_09() {
        UUID organizationId = UUID.randomUUID();

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(organizationRepository.existsBySlug("my-company"))
                .thenReturn(true);

        when(organizationRepository.save(any(Organization.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Organization result = organizationService.update(
                organizationId,
                "My Company Updated",
                "my-company"
        );

        assertThat(result.getName()).isEqualTo("My Company Updated");
        assertThat(result.getSlug()).isEqualTo("my-company");

        verify(organizationRepository).findById(organizationId);
        verify(organizationRepository).existsBySlug("my-company");
        verify(organizationRepository).save(organization);
    }
    @Test
    @DisplayName("Should reject organization search with null ID")
    void test_10() {
        assertThatThrownBy(() -> organizationService.findById(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Organization ID is required");

        verifyNoInteractions(organizationRepository);
    }
    @Test
    @DisplayName("Should reject organization search with null or blank slug")
    void test_11() {
        assertThatThrownBy(() -> organizationService.findBySlug(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Organization slug is required");

        assertThatThrownBy(() -> organizationService.findBySlug(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Organization slug is required");

        assertThatThrownBy(() -> organizationService.findBySlug("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Organization slug is required");

        verifyNoInteractions(organizationRepository);
    }
    @Test
    @DisplayName("Should reject organization status change with null status")
    void test_12() {
        UUID organizationId = UUID.randomUUID();

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        assertThatThrownBy(() -> organizationService.changeStatus(
                organizationId,
                null
        ))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Organization status is required");

        assertThat(organization.getStatus()).isEqualTo(OrganizationStatus.ACTIVE);

        verify(organizationRepository).findById(organizationId);
        verify(organizationRepository, never()).save(any(Organization.class));
    }
}