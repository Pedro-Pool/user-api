package com.user.identity.repository;

import com.user.identity.entity.PasswordRecoveryToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PasswordRecoveryTokenRepository extends JpaRepository<PasswordRecoveryToken, UUID> {

    Optional<PasswordRecoveryToken> findByTokenHash(byte[] tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordRecoveryToken> findByTokenHashAndUsedAtIsNullAndRevokedAtIsNull(byte[] tokenHash);

    List<PasswordRecoveryToken> findAllByUser_IdAndUsedAtIsNullAndRevokedAtIsNull(UUID userId);

    List<PasswordRecoveryToken> findAllByUser_Id(UUID userId);
}
