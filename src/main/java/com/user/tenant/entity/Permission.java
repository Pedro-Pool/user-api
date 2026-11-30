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

    @Column(name = "description")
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

        this.code = normalizedValue(code, "code", 120);
    }
    private void setResource(String resource){

        this.resource = normalizedValue(resource, "resource", 80);
    }
    private void setAction(String action){

        this.action = normalizedValue(action, "action", 40);
    }
    private void setDescription(String description){
        if (description != null && description.length() > 255){
            throw new IllegalArgumentException("Invalid permission description");
        }

        this.description = description;
    }

    public void updateDescription(String description){
        setDescription(description);
    }

    private String normalizedValue(String value, String field, int maxLength){

        if (value == null || value.isBlank()){
            throw new IllegalArgumentException("Invalid permission " + field);
        }

        String normalized = value.trim().toUpperCase(Locale.ROOT);

        if (normalized.length() > maxLength){
            throw new IllegalArgumentException("Invalid permission " + field);
        }

        return normalized;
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
