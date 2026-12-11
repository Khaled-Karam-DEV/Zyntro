package com.zyntro.api.verification.repository;

import com.zyntro.api.verification.domain.VerificationToken;
import com.zyntro.api.verification.domain.VerificationTokenType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface VerificationTokenRepository extends JpaRepository<VerificationToken, UUID> {

    Optional<VerificationToken> findByTokenHashAndTokenType(String tokenHash, VerificationTokenType tokenType);

    @Modifying
    @Query("UPDATE VerificationToken t SET t.revoked = true WHERE t.userId = :userId AND t.tokenType = :tokenType AND t.used = false AND t.revoked = false")
    void revokeActiveByUserIdAndType(@Param("userId") UUID userId, @Param("tokenType") VerificationTokenType tokenType);

    void deleteAllByUserId(UUID userId);
}
