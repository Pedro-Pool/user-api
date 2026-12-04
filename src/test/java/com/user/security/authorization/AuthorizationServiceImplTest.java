package com.user.security.authorization;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthorizationServiceImplTest {

    @Mock
    private AuthorizationRepository authorizationRepository;

    private static final Instant NOW =
            Instant.parse("2026-11-30T12:00:00Z");

    private AuthorizationServiceImpl authorizationService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        authorizationService =
                new AuthorizationServiceImpl(authorizationRepository, clock);
    }

    @Test
    @DisplayName("Should return true when user has permission")
    void test_01() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        String permissionCode = "USER.READ";

        when(authorizationRepository.existsPermissionForUser(
                userId,
                organizationId,
                permissionCode,
                NOW
        )).thenReturn(true);

        boolean result = authorizationService.hasPermission(
                userId,
                organizationId,
                permissionCode
        );

        assertThat(result).isTrue();

        verify(authorizationRepository).existsPermissionForUser(
                userId,
                organizationId,
                permissionCode,
                NOW
        );
    }
    @Test
    @DisplayName("Should return false when user does not have permission")
    void test_02() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        String permissionCode = "USER.READ";

        when(authorizationRepository.existsPermissionForUser(
                userId, organizationId, permissionCode, NOW
        )).thenReturn(false);

        boolean result = authorizationService.hasPermission(
                userId, organizationId, permissionCode
        );

        assertThat(result).isFalse();

        verify(authorizationRepository).existsPermissionForUser(
                userId, organizationId, permissionCode, NOW
        );
    }
    @Test
    @DisplayName("Should normalize permission code")
    void test_03() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        when(authorizationRepository.existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        )).thenReturn(true);

        boolean result = authorizationService.hasPermission(
                userId, organizationId, " user.read "
        );

        assertThat(result).isTrue();

        verify(authorizationRepository).existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        );
    }
    @Test
    @DisplayName("Should throw NullPointerException when permission code is null")
    void test_04() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        assertThatThrownBy(() ->
                authorizationService.hasPermission(
                        userId, organizationId, null
                )
        ).isInstanceOf(NullPointerException.class);

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should throw IllegalArgumentException when permission code is empty")
    void test_05() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        assertThatThrownBy(() ->
                authorizationService.hasPermission(
                        userId, organizationId, ""
                )
        ).isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should throw IllegalArgumentException when permission code contains only whitespace")
    void test_06() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        assertThatThrownBy(() ->
                authorizationService.hasPermission(
                        userId, organizationId, "   "
                )
        ).isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should throw NullPointerException when user ID is null")
    void test_07() {
        UUID organizationId = UUID.randomUUID();

        assertThatThrownBy(() ->
                authorizationService.hasPermission(
                        null, organizationId, "USER.READ"
                )
        ).isInstanceOf(NullPointerException.class);

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should throw NullPointerException when organization ID is null")
    void test_08() {
        UUID userId = UUID.randomUUID();

        assertThatThrownBy(() ->
                authorizationService.hasPermission(
                        userId, null, "USER.READ"
                )
        ).isInstanceOf(NullPointerException.class);

        verifyNoInteractions(authorizationRepository);
    }
    @Test
    @DisplayName("Should use injected clock instant when checking permission")
    void test_09() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        when(authorizationRepository.existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        )).thenReturn(true);

        authorizationService.hasPermission(
                userId, organizationId, "USER.READ"
        );

        verify(authorizationRepository).existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        );
    }
    @Test
    @DisplayName("Should propagate repository exception")
    void test_10() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        RuntimeException exception =
                new RuntimeException("Database error");

        when(authorizationRepository.existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        )).thenThrow(exception);

        assertThatThrownBy(() ->
                authorizationService.hasPermission(
                        userId, organizationId, "USER.READ"
                )
        ).isSameAs(exception);

        verify(authorizationRepository).existsPermissionForUser(
                userId, organizationId, "USER.READ", NOW
        );
    }
    @Test
    @DisplayName("Should not throw exception when user has permission")
    void test_11() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        String permissionCode = "USER.READ";

        when(authorizationRepository.existsPermissionForUser(
                userId, organizationId, permissionCode, NOW
        )).thenReturn(true);

        assertThatCode(() ->
                authorizationService.requirePermission(
                        userId, organizationId, permissionCode
                )
        ).doesNotThrowAnyException();

        verify(authorizationRepository).existsPermissionForUser(
                userId, organizationId, permissionCode, NOW
        );
    }
    @Test
    @DisplayName("Should throw AccessDeniedException when user does not have permission")
    void test_12() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        String permissionCode = "USER.READ";

        when(authorizationRepository.existsPermissionForUser(
                userId, organizationId, permissionCode, NOW
        )).thenReturn(false);

        assertThatThrownBy(() ->
                authorizationService.requirePermission(
                        userId, organizationId, permissionCode
                )
        ).isInstanceOf(AccessDeniedException.class);

        verify(authorizationRepository).existsPermissionForUser(
                userId, organizationId, permissionCode, NOW
        );
    }
}