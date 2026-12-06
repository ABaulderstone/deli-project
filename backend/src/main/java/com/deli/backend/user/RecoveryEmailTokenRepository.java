package com.deli.backend.user;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.deli.backend.user.entities.RecoveryEmailToken;

public interface RecoveryEmailTokenRepository extends JpaRepository<RecoveryEmailToken, UUID> {
    Optional<RecoveryEmailToken> findByTokenHash(String tokenHash);
}
