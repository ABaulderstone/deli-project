package com.deli.backend.common.factory.auth;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.user.entities.User;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Builds access tokens that JwtService can't produce, signed with the real secret so
 * that only the property under test (e.g. expiry) makes them invalid.
 */
@Component
@Profile("test")
public class AccessTokenFactory {

    private final SecretKey key;

    public AccessTokenFactory(@Value("${app.jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String createExpired(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(user.getId().toString())
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now.minus(Duration.ofMinutes(30))))
                .expiration(Date.from(now.minus(Duration.ofMinutes(15))))
                .signWith(key)
                .compact();
    }

    /**
     * A valid, unexpired token for an arbitrary role claim, which may not exist in {@code Role}
     * (e.g. {@code SITE_BUILD}). Simulates a non-staff principal so tests can check that access
     * rules deny anything that isn't explicitly allowed.
     */
    public String createWithRole(String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(UUID.randomUUID().toString())
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofMinutes(15))))
                .signWith(key)
                .compact();
    }
}
