package com.deli.backend.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.deli.backend.auth.entities.RefreshToken;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository repository;
    private static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(7);

    public RefreshTokenService(RefreshTokenRepository repository) {
        this.repository = repository;
    }

    public String issue(UUID userId) {
        String raw = generateSecureToken();

        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setTokenHash(hash(raw));
        token.setExpiresAt(Instant.now().plus(REFRESH_TOKEN_TTL));
        repository.save(token);

        return raw;
    }

    public RotatedToken validateAndRotate(String rawToken) {
        RefreshToken token = repository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new RuntimeException("No token found"));

        if (token.getRevokedAt() != null) {
            // token was already rotated away once — this is a reused token,
            // which only happens if a copy exists somewhere it shouldn't
            revokeAllForUser(token.getUserId());
            throw new RuntimeException("Refresh token reuse detected");
        }

        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw new RuntimeException("Refresh token expired");
        }

        token.setRevokedAt(Instant.now());
        repository.save(token);

        String newRawToken = issue(token.getUserId());

        return new RotatedToken(token.getUserId(), newRawToken);
    }

    public void revokeAllForUser(UUID userId) {
        repository.revokeAllForUser(userId, Instant.now());
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
