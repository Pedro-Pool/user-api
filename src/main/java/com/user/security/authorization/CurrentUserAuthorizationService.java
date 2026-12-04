package com.user.security.authorization;


import com.user.security.authentication.AuthenticatedUserContext;
import com.user.security.context.TenantContext;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.UUID;

@Service
public class CurrentUserAuthorizationService {

    private final AuthenticatedUserContext authenticatedUserContext;
    private final AuthorizationService authorizationService;

    public CurrentUserAuthorizationService(
            AuthenticatedUserContext authenticatedUserContext,
            AuthorizationService authorizationService) {

        this.authenticatedUserContext = Objects.requireNonNull(authenticatedUserContext,
                "authenticatedUserContext must not be null");
        this.authorizationService = Objects.requireNonNull(authorizationService,
                "AuthorizationService must not be null");
    }

    public boolean hasPermission(String permissionCode){
        UUID userId = authenticatedUserContext.getCurrentUserId();
        UUID organizationId = getCurrentOrganizationId();

        return authorizationService.hasPermission(userId, organizationId, permissionCode);
    }

    public void requirePermission(String permissionCode){
        UUID userId = authenticatedUserContext.getCurrentUserId();
        UUID organizationId = getCurrentOrganizationId();

        authorizationService.requirePermission(userId, organizationId, permissionCode);
    }

    private UUID getCurrentOrganizationId(){
        UUID organizationId = TenantContext.getOrganizationId();

        if (organizationId == null){
            throw new IllegalStateException("No organization found in the current tenant context");
        }

        return organizationId;
    }
}
