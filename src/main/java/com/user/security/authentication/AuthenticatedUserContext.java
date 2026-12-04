package com.user.security.authentication;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class AuthenticatedUserContext {

    public AuthenticatedUser getCurrentUser(){
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()){
            throw new AuthenticationCredentialsNotFoundException("Not authenticated user not found");
        }

        Object principal = authentication.getPrincipal();

        if (!(principal instanceof AuthenticatedUser authenticatedUser)){
            throw new AuthenticationCredentialsNotFoundException("Authentication principal is not an AuthenticatedUser");
        }

        return authenticatedUser;
    }

    public UUID getCurrentUserId(){
        return getCurrentUser().userId();
    }
    public UUID getCurrentSessionId(){
        return getCurrentUser().sessionId();
    }
}
