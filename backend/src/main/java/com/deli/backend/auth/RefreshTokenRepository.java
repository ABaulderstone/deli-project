package com.deli.backend.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.deli.backend.auth.entities.RefreshToken;
import com.deli.backend.auth.entities.RevocationReason;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Revokes one token only if it's still active, atomically. Returns the number of rows updated:
     * 0 means another request revoked it first (e.g. a concurrent refresh with the same token).
     */
    @Modifying
    @Query("UPDATE RefreshToken t SET t.revokedAt = :revokedAt, t.revokedReason = :reason "
            + "WHERE t.id = :id AND t.revokedAt IS NULL")
    int revokeIfActive(@Param("id") UUID id, @Param("revokedAt") Instant revokedAt,
            @Param("reason") RevocationReason reason);

    /** Like {@link #revokeAllForUser}, but keeps the token with {@code keepHash} (the caller's own session). */
    @Modifying
    @Query("UPDATE RefreshToken t SET t.revokedAt = :revokedAt, t.revokedReason = :reason "
            + "WHERE t.userId = :userId AND t.revokedAt IS NULL AND t.tokenHash <> :keepHash")
    void revokeAllForUserExcept(@Param("userId") UUID userId, @Param("keepHash") String keepHash,
            @Param("revokedAt") Instant revokedAt, @Param("reason") RevocationReason reason);

    @Modifying
    @Query("UPDATE RefreshToken t SET t.revokedAt = :revokedAt, t.revokedReason = :reason "
            + "WHERE t.userId = :userId AND t.revokedAt IS NULL")
    void revokeAllForUser(@Param("userId") UUID userId, @Param("revokedAt") Instant revokedAt,
            @Param("reason") RevocationReason reason);

}
