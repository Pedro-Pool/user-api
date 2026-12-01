package com.user.identity.entity;

import com.user.security.session.SessionRevocationReason;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "user_sessions")
public class UserSession {

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "device_name", length = 150)
    private String deviceName;

    @JdbcTypeCode(SqlTypes.INET)
    @Column(name = "ip_address", columnDefinition = "inet")
    private String ipAddress;

    @Column(name = "user_agent", columnDefinition = "text")
    private String userAgent;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "revocation_reason", length = 100)
    private SessionRevocationReason revocationReason;

    @Column(name = "refresh_token_family_id", nullable = false, updatable = false)
    private UUID refreshTokenFamilyId;

    @Transient
    private Clock clock = Clock.systemUTC();

    protected UserSession(){}

    public UserSession(User user, String deviceName, String ipAddress, String userAgent, Instant expiresAt) {
        this(user, deviceName, ipAddress, userAgent, expiresAt, Clock.systemUTC());
    }

    public UserSession(
            User user,
            String deviceName,
            String ipAddress,
            String userAgent,
            Instant expiresAt,
            Clock clock) {

        this.user = Objects.requireNonNull(user, "User is required");
        this.clock = Objects.requireNonNull(clock, "Clock is required");
        this.expiresAt = Objects.requireNonNull(expiresAt, "Expiration is required");

        this.deviceName = deviceName;
        this.ipAddress = ipAddress;
        this.userAgent = userAgent;
        this.refreshTokenFamilyId = UUID.randomUUID();

        initializeTimestamps();
    }

    private void initializeTimestamps(){
        Instant now = Instant.now(clock);

        if (!expiresAt.isAfter(now)){
            throw new IllegalArgumentException("Session expiration must be in the future");
        }

        if (createdAt == null){
            createdAt = now;
        }

        if (lastSeenAt == null){
            lastSeenAt = createdAt;
        }

    }

    @PrePersist
    protected void onCreate(){
        initializeTimestamps();
    }

    public void updateLastSeenAt(Instant lastSeenAt){
        Objects.requireNonNull(lastSeenAt, "Last see time is required");

        if (revokedAt != null){
            throw new IllegalStateException("Revoked session cannot be updated");
        }

        if (lastSeenAt.isBefore(this.lastSeenAt)){
            throw new IllegalArgumentException("Last see time cannot move backwards");
        }

        this.lastSeenAt = lastSeenAt;
    }

    public void revoke(SessionRevocationReason reason, Instant revokedAt){
        Objects.requireNonNull(reason, "Revocation reason is required");
        Objects.requireNonNull(revokedAt    , "Revocation time is required");

        if (this.revokedAt != null){
            return;
        }

        if (revokedAt.isBefore(createdAt)){
            throw new IllegalArgumentException("Revocation time cannot precede session creation");
        }

        this.revokedAt = revokedAt;
        this.revocationReason = reason;
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public SessionRevocationReason getRevocationReason() {
        return revocationReason;
    }

    public UUID getRefreshTokenFamilyId() {
        return refreshTokenFamilyId;
    }
}
