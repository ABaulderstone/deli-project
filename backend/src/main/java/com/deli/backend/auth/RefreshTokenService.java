package com.deli.backend.auth;

import java.time.Duration;
import java.time.Instant;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.deli.backend.auth.entities.RefreshToken;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.common.exceptions.TokenReuseDetectedException;

import jakarta.transaction.Transactional;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository repository;
    private static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(7);

    public RefreshTokenService(RefreshTokenRepository repository) {
        this.repository = repository;
    }

    public String issue(UUID userId) {
        String raw = TokenUtils.generateSecureToken();

        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setTokenHash(TokenUtils.hash(raw));
        token.setExpiresAt(Instant.now().plus(REFRESH_TOKEN_TTL));
        repository.save(token);

        return raw;
    }

    @Transactional(dontRollbackOn = TokenReuseDetectedException.class)
    public RotatedToken validateAndRotate(String rawToken) {
        RefreshToken token = repository.findByTokenHash(TokenUtils.hash(rawToken))
                .orElseThrow(() -> new InvalidTokenException("No token found"));

        if (token.getRevokedAt() != null) {
            // token was already rotated away once — this is a reused token,
            // which only happens if a copy exists somewhere it shouldn't
            revokeAllForUser(token.getUserId());
            throw new TokenReuseDetectedException("Refresh token reuse detected");
        }

        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw new InvalidTokenException("Refresh token expired");
        }

        token.setRevokedAt(Instant.now());
        repository.save(token);

        String newRawToken = issue(token.getUserId());

        return new RotatedToken(token.getUserId(), newRawToken);
    }

    /**
     * Ends one session (logout on this device): revokes the given refresh token only. Unknown or
     * already-revoked tokens are a no-op, so logout never fails.
     */
    @Transactional
    public void revoke(String rawToken) {
        repository.findByTokenHash(TokenUtils.hash(rawToken))
                .filter(token -> token.getRevokedAt() == null)
                .ifPresent(token -> {
                    token.setRevokedAt(Instant.now());
                    repository.save(token);
                });
    }

    public void revokeAllForUser(UUID userId) {
        repository.revokeAllForUser(userId, Instant.now());
    }

}
