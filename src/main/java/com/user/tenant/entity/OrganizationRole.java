package com.user.tenant.entity;


import jakarta.persistence.*;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "organization_roles")
public class OrganizationRole {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(name = "code", nullable = false, length = 60)
    private String code;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "system_role", nullable = false)
    private boolean systemRole = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Transient
    private Clock clock = Clock.systemUTC();

    protected OrganizationRole(){}

    public OrganizationRole(Organization organization, String code, String name, String description) {
        this(organization, code, name, description, Clock.systemUTC());
    }

    public OrganizationRole(Organization organization, String code, String name, String description, Clock clock) {

        this.id = UUID.randomUUID();
        setCode(code);
        setName(name);
        setDescription(description);
        this.organization = Objects.requireNonNull(organization, "Organization is required");
        this.clock = Objects.requireNonNull(clock, "Clock is required");
    }
    public void updateName(String name){
        setName(name);
    }
    public void updateDescription(String description){
        setDescription(description);
    }

    private void setCode(String code){

        this.code = normalizedCode(code);
    }

    public static String normalizedCode(String code){
        if (code == null || code.isBlank()){
            throw new IllegalArgumentException("Invalid role code");
        }

        String normalized = code.trim().toUpperCase(Locale.ROOT);

        if (normalized.length() > 60){
            throw new IllegalArgumentException("Invalid role code");
        }

        return normalized;
    }

    private void setName(String name){

        String normalized = name == null ? null : name.trim();

        if (normalized == null || normalized.isBlank() || normalized.length() > 100){
            throw new IllegalArgumentException("Invalid role name");
        }

        this.name = normalized;
    }

    private void setDescription(String description){
        if (description != null && description.length() > 255){
            throw new IllegalArgumentException("Invalid role description");
        }

        this.description = description;
    }

    @PrePersist
    protected void onCreate(){
        Instant now = Instant.now(clock);
        createdAt = now;
        updatedAt = now;
    }
    @PreUpdate
    protected void onUpdate(){
        updatedAt = Instant.now(clock);
    }

    public UUID getId() {
        return id;
    }

    public Organization getOrganization() {
        return organization;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public boolean isSystemRole() {
        return systemRole;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
