package com.user.security.authorization;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Service
public class AuthorizationServiceImpl implements AuthorizationService {

    private final AuthorizationRepository authorizationRepository;
    private final Clock clock;

    public AuthorizationServiceImpl(
            AuthorizationRepository authorizationRepository,
            Clock clock
    ) {
        this.authorizationRepository = Objects.requireNonNull(
                authorizationRepository,
                "AuthorizationRepository must not be null"
        );

        this.clock = Objects.requireNonNull(
                clock,
                "Clock must not be null"
        );
    }

    @Override
    public boolean hasPermission(
            UUID userId,
            UUID organizationId,
            String permissionCode
    ) {
        Objects.requireNonNull(userId, "User ID must not be null");
        Objects.requireNonNull(organizationId, "Organization ID must not be null");

        String normalizedPermissionCode = normalizePermissionCode(permissionCode);

        return authorizationRepository.existsPermissionForUser(
                userId,
                organizationId,
                normalizedPermissionCode,
                Instant.now(clock)
        );
    }

    @Override
    public void requirePermission(
            UUID userId,
            UUID organizationId,
            String permissionCode
    ) {
        if (!hasPermission(userId, organizationId, permissionCode)) {
            throw new AccessDeniedException(
                    "User does not have the required permission"
            );
        }
    }

    private String normalizePermissionCode(String permissionCode) {
        Objects.requireNonNull(
                permissionCode,
                "Permission code must not be null"
        );

        String normalized = permissionCode.trim().toUpperCase(Locale.ROOT);

        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(
                    "Permission code must not be blank"
            );
        }

        return normalized;
    }
}