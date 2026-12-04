package com.user.security.authentication;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticatedUserContextTest {

    private AuthenticatedUserContext authenticatedUserContext;

    private AuthenticatedUser authenticatedUser;

    private UUID userId;
    private UUID sessionId;

    @BeforeEach
    void setUp() {
        authenticatedUserContext = new AuthenticatedUserContext();

        userId = UUID.randomUUID();
        sessionId = UUID.randomUUID();

        authenticatedUser = new AuthenticatedUser(userId, sessionId);

        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }
    @Test
    @DisplayName("Should return the current authenticated user")
    void test_01() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                authenticatedUser,
                null,
                java.util.List.of()
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        AuthenticatedUser result = authenticatedUserContext.getCurrentUser();

        assertNotNull(result);
        assertEquals(userId, result.userId());
        assertEquals(sessionId, result.sessionId());
    }

    @Test
    @DisplayName("Should return the current authenticated user ID")
    void test_02() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                authenticatedUser,
                null,
                java.util.List.of()
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        UUID result = authenticatedUserContext.getCurrentUserId();

        assertEquals(userId, result);
    }

    @Test
    @DisplayName("Should return the current authenticated session ID")
    void test_03() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                authenticatedUser,
                null,
                java.util.List.of()
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        UUID result = authenticatedUserContext.getCurrentSessionId();

        assertEquals(sessionId, result);
    }

    @Test
    @DisplayName("Should return the same authenticated user instance")
    void test_04() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                authenticatedUser,
                null,
                java.util.List.of()
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        AuthenticatedUser result = authenticatedUserContext.getCurrentUser();

        assertSame(authenticatedUser, result);
    }

    @Test
    @DisplayName("Should reject when authentication is not present")
    void test_05() {
        SecurityContextHolder.clearContext();

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> authenticatedUserContext.getCurrentUser()
        );
    }

    @Test
    @DisplayName("Should reject when authentication is not authenticated")
    void test_06() {
        var authentication = UsernamePasswordAuthenticationToken.unauthenticated(
                authenticatedUser,
                null
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> authenticatedUserContext.getCurrentUser()
        );
    }

    @Test
    @DisplayName("Should reject when authentication principal is null")
    void test_07() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                null,
                null,
                java.util.List.of()
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> authenticatedUserContext.getCurrentUser()
        );
    }

    @Test
    @DisplayName("Should reject anonymous authentication")
    void test_08() {
        var authentication = new AnonymousAuthenticationToken(
                "anonymous-key",
                "anonymousUser",
                java.util.List.of(
                        new SimpleGrantedAuthority("ROLE_ANONYMOUS")
                )
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> authenticatedUserContext.getCurrentUser()
        );
    }

    @Test
    @DisplayName("Should reject when principal is a string")
    void test_09() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "user",
                null,
                java.util.List.of()
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> authenticatedUserContext.getCurrentUser()
        );
    }

    @Test
    @DisplayName("Should reject when principal is an unexpected object")
    void test_10() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                new Object(),
                null,
                java.util.List.of()
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> authenticatedUserContext.getCurrentUser()
        );
    }

    @Test
    @DisplayName("Should reject when retrieving user ID from an invalid principal")
    void test_11() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "invalid-principal",
                null,
                java.util.List.of()
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> authenticatedUserContext.getCurrentUserId()
        );
    }

    @Test
    @DisplayName("Should reject when retrieving session ID from an invalid principal")
    void test_12() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "invalid-principal",
                null,
                java.util.List.of()
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> authenticatedUserContext.getCurrentSessionId()
        );
    }
}