package com.user.security.authorization;

import com.user.security.authentication.AuthenticatedUserContext;
import com.user.security.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CurrentUserAuthorizationServiceTest {

    @Mock
    private AuthenticatedUserContext authenticatedUserContext;

    @Mock
    private AuthorizationService authorizationService;

    private CurrentUserAuthorizationService currentUserAuthorizationService;

    private UUID userId;
    private UUID organizationId;

    private String permissionCode;

    @BeforeEach
    void setUp() {
        currentUserAuthorizationService = new CurrentUserAuthorizationService(
                authenticatedUserContext,
                authorizationService
        );

        userId = UUID.randomUUID();
        organizationId = UUID.randomUUID();

        permissionCode = "USER.READ";

        TenantContext.clear();

        when(authenticatedUserContext.getCurrentUserId())
                .thenReturn(userId);

        TenantContext.setOrganizationId(organizationId);

        assertEquals(organizationId, TenantContext.getOrganizationId());
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Should return true when current user has permission")
    void test_01() {
        when(authorizationService.hasPermission(
                userId,
                organizationId,
                permissionCode
        )).thenReturn(true);

        boolean result = currentUserAuthorizationService.hasPermission(permissionCode);

        assertTrue(result);
    }

    @Test
    @DisplayName("Should return false when current user does not have permission")
    void test_02() {
        when(authorizationService.hasPermission(
                userId,
                organizationId,
                permissionCode
        )).thenReturn(false);

        boolean result = currentUserAuthorizationService.hasPermission(permissionCode);

        assertFalse(result);
    }

    @Test
    @DisplayName("Should pass current user and organization IDs and permission code")
    void test_03() {
        when(authorizationService.hasPermission(
                userId,
                organizationId,
                permissionCode
        )).thenReturn(true);

        currentUserAuthorizationService.hasPermission(permissionCode);

        verify(authorizationService).hasPermission(
                userId,
                organizationId,
                permissionCode
        );
    }

    @Test
    @DisplayName("Should check permission only once")
    void test_04() {
        when(authorizationService.hasPermission(
                userId,
                organizationId,
                permissionCode
        )).thenReturn(true);

        currentUserAuthorizationService.hasPermission(permissionCode);

        verify(authorizationService, times(1)).hasPermission(
                userId,
                organizationId,
                permissionCode
        );
    }

    @Test
    @DisplayName("Should not throw exception when current user has permission")
    void test_05() {
        doNothing().when(authorizationService).requirePermission(
                userId,
                organizationId,
                permissionCode
        );

        assertDoesNotThrow(
                () -> currentUserAuthorizationService.requirePermission(permissionCode)
        );
    }

    @Test
    @DisplayName("Should propagate access denied exception when current user does not have permission")
    void test_06() {
        doThrow(new AccessDeniedException("Access denied"))
                .when(authorizationService)
                .requirePermission(userId, organizationId, permissionCode);

        assertThrows(
                AccessDeniedException.class,
                () -> currentUserAuthorizationService.requirePermission(permissionCode)
        );
    }

    @Test
    @DisplayName("Should pass current user and organization IDs and permission code")
    void test_07() {
        currentUserAuthorizationService.requirePermission(permissionCode);

        verify(authorizationService).requirePermission(
                userId,
                organizationId,
                permissionCode
        );
    }

    @Test
    @DisplayName("Should check permission only once")
    void test_08() {
        currentUserAuthorizationService.requirePermission(permissionCode);

        verify(authorizationService, times(1)).requirePermission(
                userId,
                organizationId,
                permissionCode
        );
    }

    @Test
    @DisplayName("Should reject permission check when no authenticated user exists")
    void test_09() {
        when(authenticatedUserContext.getCurrentUserId())
                .thenThrow(new AuthenticationCredentialsNotFoundException(
                        "No authenticated user found"
                ));

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> currentUserAuthorizationService.hasPermission(permissionCode)
        );

        verifyNoInteractions(authorizationService);
    }

    @Test
    @DisplayName("Should reject permission requirement when no authenticated user exists")
    void test_10() {
        when(authenticatedUserContext.getCurrentUserId())
                .thenThrow(new AuthenticationCredentialsNotFoundException(
                        "No authenticated user found"
                ));

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> currentUserAuthorizationService.requirePermission(permissionCode)
        );

        verifyNoInteractions(authorizationService);
    }

    @Test
    @DisplayName("Should reject permission check when no organization exists")
    void test_11() {
        TenantContext.clear();

        assertThrows(
                IllegalStateException.class,
                () -> currentUserAuthorizationService.hasPermission(permissionCode)
        );

        verifyNoInteractions(authorizationService);
    }

    @Test
    @DisplayName("Should reject permission requirement when no organization exists")
    void test_12() {
        TenantContext.clear();

        assertThrows(
                IllegalStateException.class,
                () -> currentUserAuthorizationService.requirePermission(permissionCode)
        );

        verifyNoInteractions(authorizationService);
    }

    @Test
    @DisplayName("Should propagate exception from authorization service when checking permission")
    void test_13() {
        when(authorizationService.hasPermission(
                userId,
                organizationId,
                permissionCode
        )).thenThrow(new IllegalStateException("Authorization service failure"));

        assertThrows(
                IllegalStateException.class,
                () -> currentUserAuthorizationService.hasPermission(permissionCode)
        );
    }

    @Test
    @DisplayName("Should propagate exception from authorization service when requiring permission")
    void test_14() {
        doThrow(new IllegalStateException("Authorization service failure"))
                .when(authorizationService)
                .requirePermission(userId, organizationId, permissionCode);

        assertThrows(
                IllegalStateException.class,
                () -> currentUserAuthorizationService.requirePermission(permissionCode)
        );
    }

    @Test
    @DisplayName("Should use the current organization on each permission check")
    void test_15() {
        UUID anotherOrganizationId = UUID.randomUUID();

        currentUserAuthorizationService.hasPermission(permissionCode);

        TenantContext.setOrganizationId(anotherOrganizationId);

        currentUserAuthorizationService.hasPermission(permissionCode);

        verify(authorizationService).hasPermission(
                userId,
                organizationId,
                permissionCode
        );

        verify(authorizationService).hasPermission(
                userId,
                anotherOrganizationId,
                permissionCode
        );

        verify(authorizationService, times(2)).hasPermission(
                any(UUID.class),
                any(UUID.class),
                eq(permissionCode)
        );
    }

    @Test
    @DisplayName("Should use the current organization on each permission requirement")
    void test_16() {
        UUID anotherOrganizationId = UUID.randomUUID();

        currentUserAuthorizationService.requirePermission(permissionCode);

        TenantContext.setOrganizationId(anotherOrganizationId);

        currentUserAuthorizationService.requirePermission(permissionCode);

        verify(authorizationService).requirePermission(
                userId,
                organizationId,
                permissionCode
        );

        verify(authorizationService).requirePermission(
                userId,
                anotherOrganizationId,
                permissionCode
        );

        verify(authorizationService, times(2)).requirePermission(
                any(UUID.class),
                any(UUID.class),
                eq(permissionCode)
        );
    }

}