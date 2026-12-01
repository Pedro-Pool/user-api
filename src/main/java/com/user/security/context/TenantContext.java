package com.user.security.context;

import java.util.Objects;
import java.util.UUID;

public final class TenantContext {

    private static final ThreadLocal<UUID> ORGANIZATION_ID = new ThreadLocal<>();

    private TenantContext(){
        throw new UnsupportedOperationException("Utility class not be instantiated");
    }

    public static void setOrganizationId(UUID organizationId){
        ORGANIZATION_ID.set(Objects.requireNonNull(organizationId, "Organization ID is required"));
    }

    public static UUID getOrganizationId(){
        return ORGANIZATION_ID.get();
    }

    public static void clear(){
        ORGANIZATION_ID.remove();
    }
}
