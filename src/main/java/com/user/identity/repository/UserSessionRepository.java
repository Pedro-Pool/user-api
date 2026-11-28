package com.user.identity.repository;

import com.user.identity.entity.UserSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserSessionRepository extends JpaRepository<UserSession, UUID> {

    Optional<UserSession> findByIdAndUser_Id(UUID sessionId, UUID userId);

    List<UserSession> findAllByUser_Id(UUID userId);

    List<UserSession> findAllByUser_IdAndRevokedAtIsNull(UUID userId);

    List<UserSession> findAllByExpiresAtLessThanEqual(Instant now);

    @Query("""
            SELECT COUNT(s)
            FROM UserSession s
            WHERE s.user.id = :userId
              AND s.revokedAt IS NULL
              AND s.expiresAt > :now
              AND s.lastSeenAt > :inactivityThreshold
            """)
    long countActiveSessions(
            @Param("userId") UUID userId,
            @Param("now") Instant now,
            @Param("inactivityThreshold") Instant inactivityThreshold
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s
            FROM UserSession s
            WHERE s.id = :sessionId
""")
    Optional<UserSession> findByIdForUpdate(
            @Param("sessionId") UUID sessionId
    );
}
