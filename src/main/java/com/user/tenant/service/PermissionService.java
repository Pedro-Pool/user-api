package com.user.tenant.service;


import com.user.tenant.entity.Permission;
import com.user.tenant.exception.PermissionAlreadyExistsException;
import com.user.tenant.exception.PermissionNotFoundException;
import com.user.tenant.repository.PermissionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

import static com.user.tenant.entity.Permission.normalizedValue;

@Service
public class PermissionService {

    private final PermissionRepository permissionRepository;

    public PermissionService(PermissionRepository permissionRepository) {
        this.permissionRepository = Objects.requireNonNull(permissionRepository
                , "PermissionRepository is required");
    }

    @Transactional
    public Permission create(String resource, String action, String description){
        Permission permission = new Permission(resource, action, description);

        if (permissionRepository.existsByCode(permission.getCode())){
            throw new PermissionAlreadyExistsException(permission.getCode());
        }

        if (permissionRepository.existsByResourceAndAction(permission.getResource(), permission.getAction())){
            throw new PermissionAlreadyExistsException(permission.getResource(), permission.getAction());
        }

        return permissionRepository.save(permission);
    }

    @Transactional(readOnly = true)
    public Permission findById(UUID permissionId){
        Objects.requireNonNull(permissionId, "Permission ID is required");

        return permissionRepository.findById(permissionId)
                .orElseThrow(() -> new PermissionNotFoundException(permissionId));
    }

    @Transactional(readOnly = true)
    public Permission findByCode(String code){
        String normalizedCode = normalizedValue(code, "code", 121);

        return permissionRepository.findByCode(normalizedCode)
                .orElseThrow(() -> new PermissionNotFoundException(normalizedCode));
    }

    @Transactional(readOnly = true)
    public Permission findByResourceAndAction(String resource, String action){
        Permission normalizedPermission = new Permission(
                resource,
                action,
                null
        );

        return permissionRepository.findByResourceAndAction(normalizedPermission.getResource(),
                normalizedPermission.getAction()).orElseThrow(() -> new PermissionNotFoundException(
                        normalizedPermission.getResource(),
                        normalizedPermission.getAction()
        ));
    }

    @Transactional(readOnly = true)
    public Page<Permission> findAll(Pageable pageable){
        Objects.requireNonNull(pageable, "Pageable is required");

        return permissionRepository.findAll(pageable);
    }

    @Transactional
    public Permission updateDescription(UUID permissionId, String description){
        Permission permission = findById(permissionId);

        permission.updateDescription(description);

        return permissionRepository.save(permission);
    }
}
