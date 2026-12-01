package com.user.tenant.exception;

import com.user.tenant.entity.RolePermissionId;

import java.util.UUID;

public class RolePermissionNotFoundException extends RuntimeException{
    public RolePermissionNotFoundException(RolePermissionId id){
        super("Role permission assignment not found: " + id);
    }

    public RolePermissionNotFoundException(UUID organizationId, UUID roleId, UUID permissionId){
        super("Role permission assignment not found organization " + organizationId
        + ", role " + roleId + " and permission " + permissionId);
    }
}
