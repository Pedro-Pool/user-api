package com.user.identity.repository;

import com.user.identity.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.security.core.parameters.P;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(byte[] tokenHash);

    List<RefreshToken> findAllBySession_Id(UUID sessionId);

    List<RefreshToken> findAllByFamilyId(UUID familyId);

    List<RefreshToken> findAllBySession_IdAndConsumedAtIsNullAndRevokedAtIsNull(UUID sessionId);

    List<RefreshToken> findAllByExpiresAtLessThanEqual(Instant now);

    @Query("""
            SELECT COUNT(rt) > 0
            FROM RefreshToken rt
            WHERE rt.session.id = :sessionId
                AND rt.consumedAt IS NULL
                AND rt.revokedAt IS NULL
                AND rt.expiresAt > :now
            """)
    boolean existsActiveTokenBySessionId(
            @Param("sessionId") UUID sessionId,
            @Param("now") Instant now
    );

    @Query("""
            SELECT rt.session.id
            FROM RefreshToken rt
            WHERE rt.tokenHash = :tokenHash
            """)
    Optional<UUID> findSessionIdByTokenHash(
            @Param("tokenHash") byte[] tokenHash
    );

    @Query(value = """
            SELECT *
            FROM refresh_tokens
            WHERE token_hash = :tokenHash
            FOR UPDATE
            """, nativeQuery = true)
    Optional<RefreshToken> findByTokenHashForUpdate(
            @Param("tokenHash") byte[] tokenHash
    );

    @Modifying
    @Query(value = """
            UPDATE refresh_tokens
            SET consumed_at = :consumedAt
            WHERE id = :tokenId
                AND consumed_at IS NULL
                AND revoked_at IS NULL
            """, nativeQuery = true)
    int consumeIfActive(
            @Param("tokenId") UUID tokenId,
            @Param("consumedAt") Instant consumedAt
    );

    @Modifying
    @Query(value = """
            UPDATE refresh_tokens
            SET replaced_by_token_id = :replacementId   
            WHERE id = :tokenId
                AND consumed_at IS NOT NULL
                AND replaced_by_token_id IS NULL
            """, nativeQuery = true)
    int linkReplacement(
            @Param("tokenId") UUID tokenId,
            @Param("replacementId") UUID replacementId
    );
}
