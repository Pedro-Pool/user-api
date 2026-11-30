package com.user.tenant.exception;

import java.util.Objects;

public class OrganizationSlugAlreadyExistsException extends RuntimeException {
    public OrganizationSlugAlreadyExistsException(String slug) {
        super("Organization slug already exists: " + Objects.requireNonNull(slug, "Slug is require"));
    }
}
