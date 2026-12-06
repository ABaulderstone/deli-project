package com.deli.backend.auth.mfa;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.deli.backend.common.exceptions.InvalidTokenException;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * The short-lived proof that the password step passed, carried in the {@code mfa_pending} cookie
 * between the two sign-in steps. It grants nothing else.
 *
 * <p>It's signed with a key <b>derived</b> from {@code app.jwt.secret} (HMAC of the secret with a
 * fixed label), not the access-token key itself. So a pending token presented as an
 * {@code access_token} fails signature checks: it can never act as a session.
 */
@Component
public class MfaPendingTokens {

    public static final String COOKIE = "mfa_pending";
    public static final Duration TTL = Duration.ofMinutes(5);
    private static final String PURPOSE_CLAIM = "mfa";

    /** What the holder may do next: enter a code, or set two-factor up first. */
    public enum Purpose {
        VERIFY, SETUP
    }

    private final SecretKey key;
    private final Clock clock;

    public MfaPendingTokens(@Value("${app.jwt.secret}") String jwtSecret, Clock clock) {
        this.key = Keys.hmacShaKeyFor(derive(jwtSecret.getBytes(StandardCharsets.UTF_8), "mfa-pending"));
        this.clock = clock;
    }

    public String issue(UUID userId, Purpose purpose) {
        Instant now = clock.instant();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userId.toString())
                .claim(PURPOSE_CLAIM, purpose.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(TTL)))
                .signWith(key)
                .compact();
    }

    /** The user id, if the token is valid, unexpired and for {@code expected}; otherwise a 401. */
    public UUID parse(String token, Purpose expected) {
        if (token == null || token.isBlank()) {
            throw expired();
        }
        try {
            Claims claims = Jwts.parser().verifyWith(key).clock(() -> Date.from(clock.instant())).build()
                    .parseSignedClaims(token).getPayload();
            if (!expected.name().equals(claims.get(PURPOSE_CLAIM, String.class))) {
                throw expired();
            }
            return UUID.fromString(claims.getSubject());
        } catch (JwtException | IllegalArgumentException ex) {
            throw expired();
        }
    }

    private static InvalidTokenException expired() {
        return new InvalidTokenException("Your sign-in timed out or isn't valid. Sign in again.");
    }

    private static byte[] derive(byte[] secret, String label) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(label.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HmacSHA256 is not available", ex);
        }
    }
}
