package com.user.identity.entity;


import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    private static final int TOKEN_HASH_LENGTH = 32;

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private UserSession session;

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "token_hash", nullable = false, updatable = false, columnDefinition = "bytea")
    private byte[] tokenHash;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replaced_by_token_id")
    private RefreshToken replacedBy;

    @Transient
    private Clock clock = Clock.systemUTC();

    protected RefreshToken(){}

    public RefreshToken(UserSession session, byte[] tokenHash, Instant expiresAt) {
        this(session,tokenHash, expiresAt, Clock.systemUTC());
    }

    public RefreshToken(UserSession session, byte[] tokenHash, Instant expiresAt, Clock clock) {
        this.session = Objects.requireNonNull(session, "Session cannot be null");
        this.clock = Objects.requireNonNull(clock, "Clock cannot be null");

        this.tokenHash = validateTokenHash(tokenHash);

        this.familyId = Objects.requireNonNull(
                session.getRefreshTokenFamilyId(),
                "Session refresh token family ID cannot be null");
        this.issuedAt = Instant.now(clock);

        this.expiresAt = Objects.requireNonNull(expiresAt, "Expiration cannot be null");

        if (!this.expiresAt.isAfter(this.issuedAt)){
            throw new IllegalArgumentException("Expiration must be after issuance");
        }
        if (this.expiresAt.isAfter(session.getExpiresAt())){
            throw new IllegalArgumentException("Refresh token cannot outlive its session");
        }

    }

    private byte[] validateTokenHash(byte[] tokenHash){
        Objects.requireNonNull(tokenHash, "Token hash cannot be null");

        if (tokenHash.length != TOKEN_HASH_LENGTH){
            throw new IllegalArgumentException("Token hash must contain exactly 32 bytes");
        }

        return Arrays.copyOf(tokenHash, tokenHash.length);
    }

    public void consume(Instant consumedAt, RefreshToken replacement){
        Objects.requireNonNull(consumedAt, "Consumption time cannot be null");
        Objects.requireNonNull(replacement, "Replacement cannot be null");

        if (this.consumedAt != null || this.revokedAt != null){
            throw new IllegalStateException("Refresh token is already consumed or revoked");
        }

        if (!consumedAt.isBefore(expiresAt)){
            throw new IllegalStateException("Refresh token has expired");
        }
        if (consumedAt.isBefore(issuedAt)){
            throw new IllegalArgumentException("Consumption cannot precede issuance");
        }
        if (replacement == this){
            throw new IllegalArgumentException("A token cannot replace itself");
        }
        if (!sameSession(replacement)){
            throw new IllegalArgumentException("Replacement must belong to the same session");
        }
        if (!familyId.equals(replacement.familyId)){
            throw new IllegalArgumentException("Replacement must belong to the same token session");
        }
        if (replacement.consumedAt != null || replacement.revokedAt != null){
            throw new IllegalArgumentException("Replacement token must be active");
        }

        this.consumedAt = consumedAt;
        this.replacedBy = replacement;
    }

    private boolean sameSession(RefreshToken other){
        if (this.session == other.session){
            return true;
        }

        UUID currentSessionId = this.session.getId();
        UUID replacementSessionId = other.session.getId();

        return currentSessionId != null
                && currentSessionId.equals(replacementSessionId);
    }

    public void revoke(Instant revokedAt){
        Objects.requireNonNull(revokedAt, "Revocation time cannot be null");

        if (revokedAt.isBefore(issuedAt)){
            throw new IllegalArgumentException("Revocation cannot precede issuance");
        }

        if (this.revokedAt != null){
            return;
        }

        this.revokedAt = revokedAt;
    }
    public boolean isActiveAt(Instant now){
        Objects.requireNonNull(now, "Current time cannot be null");

        return consumedAt == null
                && revokedAt == null
                && now.isBefore(expiresAt);
    }

    public UUID getId() {
        return id;
    }

    public UserSession getSession() {
        return session;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public byte[] getTokenHash() {
        return Arrays.copyOf(tokenHash, tokenHash.length);
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getConsumedAt() {
        return consumedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public RefreshToken getReplacedBy() {
        return replacedBy;
    }
}
