package com.user.tenant.entity;


import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "permissions", uniqueConstraints = {
        @UniqueConstraint(
                name = "uq_permissions_resource_action",
                columnNames = {"resource", "action"}
        )
})
public class Permission {

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @Column(name = "code", nullable = false, unique = true, length = 120)
    private String code;

    @Column(name = "resource", nullable = false, length = 80)
    private String resource;

    @Column(name = "action", nullable = false, length = 40)
    private String action;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Transient
    private Clock clock = Clock.systemUTC();

    protected Permission(){}

    public Permission(String code, String resource, String action, String description) {
        this(code, resource, action, description, Clock.systemUTC());
    }

    public Permission(String code, String resource, String action, String description, Clock clock) {
        setCode(code);
        setResource(resource);
        setAction(action);
        setDescription(description);
        this.clock = Objects.requireNonNull(clock, "Clock is required");
    }

    private void setCode(String code){
        if (code == null || code.isBlank()){
            throw new IllegalArgumentException("Invalid role code");
        }

        String normalized = code.trim().toUpperCase(Locale.ROOT);

        if (code.length() > 120){
            throw new IllegalArgumentException("Invalid role code");
        }

        this.code = normalized;
    }
    private void setResource(String resource){
        if (resource == null || resource.isBlank()){
            throw new IllegalArgumentException("Invalid permission resource");
        }

        String normalized = resource.trim().toUpperCase(Locale.ROOT);

        if (resource.length() > 80){
            throw new IllegalArgumentException("Invalid permission resource");
        }

        this.resource = normalized;
    }
    private void setAction(String action){
        if (action == null || action.isBlank() || action.length() > 40){
            throw new IllegalArgumentException("Invalid permission action");
        }

        this.action = action.trim();
    }
    private void setDescription(String description){
        if (description != null && description.length() > 255){
            throw new IllegalArgumentException("Invalid permission description");
        }

        this.description = description;
    }
    @PrePersist
    protected void onCreate(){
        createdAt = Instant.now(clock);
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getResource() {
        return resource;
    }

    public String getAction() {
        return action;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
