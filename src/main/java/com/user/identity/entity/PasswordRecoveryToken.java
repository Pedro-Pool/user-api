package com.user.identity.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "password_recovery_tokens")
public class PasswordRecoveryToken {

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "token_hash", nullable = false, unique = true)
    private byte[] tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;


    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Transient
    private Clock clock = Clock.systemUTC();

    protected PasswordRecoveryToken(){}

    public PasswordRecoveryToken(User user, byte[] tokenHash, Instant expiresAt) {
        this(user, tokenHash, expiresAt, Clock.systemUTC());
    }

    public PasswordRecoveryToken(User user, byte[] tokenHash, Instant expiresAt, Clock clock) {

        if (user == null) {
            throw new IllegalArgumentException("User is required");
        }

        if (tokenHash == null || tokenHash.length != 32) {
            throw new IllegalArgumentException(
                    "Token hash must contain exactly 32 bytes"
            );
        }
        if (clock == null){
            throw new IllegalArgumentException("Clock is required");
        }

        if (expiresAt == null || !expiresAt.isAfter(Instant.now(clock))) {
            throw new IllegalArgumentException(
                    "Expiration must be in the future"
            );
        }

        this.user = user;
        this.tokenHash = tokenHash.clone();
        this.expiresAt = expiresAt;
        this.clock = clock;
    }
    @PrePersist
    protected void onCreate(){
        this.createdAt = Instant.now(clock);
    }

    public void setClock(Clock clock){
        if (clock == null){
            throw new IllegalArgumentException("Clock is required");
        }

        this.clock = clock;
    }

    public void consume(Instant now){
        if (now == null){
            throw new IllegalArgumentException("Current time is required");
        }

        if (usedAt != null || revokedAt != null || isExpired(now)){
            throw new IllegalStateException("Token is no longer active");
        }

        this.usedAt = now;
    }

    public void revoke(Instant now){
        if (now == null){
            throw new IllegalArgumentException("Current time is required");
        }

        if (usedAt == null && revokedAt == null){
            this.revokedAt = now;
        }
    }

    public boolean isExpired(Instant now){
        if (now == null){
            throw new IllegalArgumentException("Current time is required");
        }

        return !now.isBefore(expiresAt);
    }

    public boolean isActive(Instant now){
        if (now == null){
            throw new IllegalArgumentException("Current time is required");
        }

        return usedAt == null && revokedAt == null && !isExpired(now);
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public byte[] getTokenHash() {
        return tokenHash == null ? null : tokenHash.clone();
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getUsedAt() {
        return usedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
