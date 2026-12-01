package com.user.security.authorization;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthorizationServiceTest {

    private static final Instant NOW =
            Instant.parse("2026-11-30T12:00:00Z");

    private static final Clock CLOCK =
            Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    private AuthorizationRepository authorizationRepository;

    private AuthorizationService authorizationService;

    private UUID userId;
    private UUID organizationId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        organizationId = UUID.randomUUID();

        authorizationService = new AuthorizationServiceImpl(
                authorizationRepository,
                CLOCK
        );
    }

    @Test
    @DisplayName("Should return true when user has permission")
    void test_01() {

        when(authorizationRepository.existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        )).thenReturn(true);

        boolean result = authorizationService.hasPermission(
                userId,
                organizationId,
                "USER.READ"
        );

        assertTrue(result);

        verify(authorizationRepository).existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        );
    }
    @Test
    @DisplayName("Should return false when user does not have permission")
    void test_02() {

        when(authorizationRepository.existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        )).thenReturn(false);

        boolean result = authorizationService.hasPermission(
                userId,
                organizationId,
                "USER.READ"
        );

        assertFalse(result);

        verify(authorizationRepository).existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        );
    }
    @Test
    @DisplayName("Should normalize permission code before repository query")
    void test_03() {

        when(authorizationRepository.existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        )).thenReturn(true);

        boolean result = authorizationService.hasPermission(
                userId,
                organizationId,
                " user.read "
        );

        assertTrue(result);

        verify(authorizationRepository).existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        );
    }
    @Test
    @DisplayName("Should use injected clock when checking permission")
    void test_04() {

        Instant expectedTime = Instant.parse("2026-11-30T12:00:00Z");

        when(authorizationRepository.existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                expectedTime
        )).thenReturn(true);

        boolean result = authorizationService.hasPermission(
                userId,
                organizationId,
                "USER.READ"
        );

        assertTrue(result);

        verify(authorizationRepository).existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                expectedTime
        );
    }
    @Test
    @DisplayName("Should query repository only once")
    void test_05() {

        when(authorizationRepository.existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        )).thenReturn(true);

        authorizationService.hasPermission(
                userId,
                organizationId,
                "USER.READ"
        );

        verify(authorizationRepository, times(1))
                .existsPermissionForUser(
                        userId,
                        organizationId,
                        "USER.READ",
                        NOW
                );
    }
    @Test
    @DisplayName("Should reject null user ID")
    void test_06() {

        UUID nullUserId = null;

        assertThrows(
                NullPointerException.class,
                () -> authorizationService.hasPermission(
                        nullUserId,
                        organizationId,
                        "USER.READ"
                )
        );

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should reject null organization ID")
    void test_07() {

        UUID nullOrganizationId = null;

        assertThrows(
                NullPointerException.class,
                () -> authorizationService.hasPermission(
                        userId,
                        nullOrganizationId,
                        "USER.READ"
                )
        );

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should reject null permission code")
    void test_08() {

        String nullPermissionCode = null;

        assertThrows(
                NullPointerException.class,
                () -> authorizationService.hasPermission(
                        userId,
                        organizationId,
                        nullPermissionCode
                )
        );

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should reject empty permission code")
    void test_09() {

        String permissionCode = "";

        assertThrows(
                IllegalArgumentException.class,
                () -> authorizationService.hasPermission(
                        userId,
                        organizationId,
                        permissionCode
                )
        );

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should reject blank permission code")
    void test_10() {

        String permissionCode = "   ";

        assertThrows(
                IllegalArgumentException.class,
                () -> authorizationService.hasPermission(
                        userId,
                        organizationId,
                        permissionCode
                )
        );

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should not throw exception when user has required permission")
    void test_11() {

        when(authorizationRepository.existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        )).thenReturn(true);

        assertDoesNotThrow(() ->
                authorizationService.requirePermission(
                        userId,
                        organizationId,
                        "USER.READ"
                )
        );

        verify(authorizationRepository).existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        );
    }
    @Test
    @DisplayName("Should throw AccessDeniedException when user does not have required permission")
    void test_12() {

        when(authorizationRepository.existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        )).thenReturn(false);

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> authorizationService.requirePermission(
                        userId,
                        organizationId,
                        "USER.READ"
                )
        );

        verify(authorizationRepository).existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        );
    }
    @Test
    @DisplayName("Should normalize permission code before requiring permission")
    void test_13() {

        when(authorizationRepository.existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        )).thenReturn(true);

        assertDoesNotThrow(() ->
                authorizationService.requirePermission(
                        userId,
                        organizationId,
                        " user.read "
                )
        );

        verify(authorizationRepository).existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        );
    }
    @Test
    @DisplayName("Should reject null permission code when requiring permission")
    void test_14() {

        String permissionCode = null;

        assertThrows(
                NullPointerException.class,
                () -> authorizationService.requirePermission(
                        userId,
                        organizationId,
                        permissionCode
                )
        );

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should reject empty permission code when requiring permission")
    void test_15() {

        String permissionCode = "";

        assertThrows(
                IllegalArgumentException.class,
                () -> authorizationService.requirePermission(
                        userId,
                        organizationId,
                        permissionCode
                )
        );

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should reject null user ID when requiring permission")
    void test_16() {

        UUID nullUserId = null;

        assertThrows(
                NullPointerException.class,
                () -> authorizationService.requirePermission(
                        nullUserId,
                        organizationId,
                        "USER.READ"
                )
        );

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should reject null organization ID when requiring permission")
    void test_17() {

        UUID nullOrganizationId = null;

        assertThrows(
                NullPointerException.class,
                () -> authorizationService.requirePermission(
                        userId,
                        nullOrganizationId,
                        "USER.READ"
                )
        );

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should perform only one repository query when access is denied")
    void test_18() {

        when(authorizationRepository.existsPermissionForUser(
                userId,
                organizationId,
                "USER.READ",
                NOW
        )).thenReturn(false);

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> authorizationService.requirePermission(
                        userId,
                        organizationId,
                        "USER.READ"
                )
        );

        verify(authorizationRepository, times(1))
                .existsPermissionForUser(
                        userId,
                        organizationId,
                        "USER.READ",
                        NOW
                );
    }
    @Test
    @DisplayName("Should reject blank permission code when requiring permission")
    void test_19() {

        String permissionCode = "   ";

        assertThrows(
                IllegalArgumentException.class,
                () -> authorizationService.requirePermission(
                        userId,
                        organizationId,
                        permissionCode
                )
        );

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should check permissions independently for different organizations")
    void test_20() {

        UUID anotherOrganizationId = UUID.randomUUID();

        when(authorizationRepository.existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        )).thenReturn(true);

        when(authorizationRepository.existsPermissionForUser(
                userId, anotherOrganizationId, "USER.READ", NOW
        )).thenReturn(false);

        boolean firstResult = authorizationService.hasPermission(
                userId, organizationId, "USER.READ"
        );

        boolean secondResult = authorizationService.hasPermission(
                userId, anotherOrganizationId, "USER.READ"
        );

        assertTrue(firstResult);
        assertFalse(secondResult);

        verify(authorizationRepository).existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        );

        verify(authorizationRepository).existsPermissionForUser(
                userId, anotherOrganizationId, "USER.READ", NOW
        );
    }
    @Test
    @DisplayName("Should check permissions independently for different users")
    void test_21() {

        UUID anotherUserId = UUID.randomUUID();

        when(authorizationRepository.existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        )).thenReturn(true);

        when(authorizationRepository.existsPermissionForUser(
                anotherUserId, organizationId, "USER.READ", NOW
        )).thenReturn(false);

        boolean firstResult = authorizationService.hasPermission(
                userId, organizationId, "USER.READ"
        );

        boolean secondResult = authorizationService.hasPermission(
                anotherUserId, organizationId, "USER.READ"
        );

        assertTrue(firstResult);
        assertFalse(secondResult);

        verify(authorizationRepository).existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        );

        verify(authorizationRepository).existsPermissionForUser(
                anotherUserId, organizationId, "USER.READ", NOW
        );
    }
    @Test
    @DisplayName("Should propagate repository exceptions")
    void test_22() {

        when(authorizationRepository.existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        )).thenThrow(new IllegalStateException("Database error"));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> authorizationService.hasPermission(
                        userId, organizationId, "USER.READ"
                )
        );

        assertEquals("Database error", exception.getMessage());

        verify(authorizationRepository).existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        );
    }
    @Test
    @DisplayName("Should propagate repository exceptions when requiring permission")
    void test_23() {

        when(authorizationRepository.existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        )).thenThrow(new IllegalStateException("Database error"));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> authorizationService.requirePermission(
                        userId, organizationId, "USER.READ"
                )
        );

        assertEquals("Database error", exception.getMessage());

        verify(authorizationRepository).existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        );
    }
}