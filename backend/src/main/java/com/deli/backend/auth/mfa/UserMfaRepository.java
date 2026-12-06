package com.deli.backend.auth.mfa;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.deli.backend.auth.mfa.entities.UserMfa;

import jakarta.persistence.LockModeType;

public interface UserMfaRepository extends JpaRepository<UserMfa, UUID> {

    /**
     * With a write lock until the transaction ends, so two code checks for the same user run one
     * after the other: the failed-attempt count and the replay check can't be raced.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from UserMfa m where m.userId = :userId")
    Optional<UserMfa> findForUpdate(@Param("userId") UUID userId);
}
