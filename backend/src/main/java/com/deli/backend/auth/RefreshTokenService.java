package com.deli.backend.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.deli.backend.auth.entities.RefreshToken;
import com.deli.backend.auth.entities.RevocationReason;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.common.exceptions.TokenReuseDetectedException;

import jakarta.transaction.Transactional;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository repository;
    private static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(7);

    /**
     * How long a just-rotated token is tolerated before reusing it counts as theft. It covers two
     * benign cases: two tabs refreshing at once with the same cookie, and a refresh response lost
     * on the network (the server rotated, the client never got the new cookie). Inside the window
     * the caller just gets 401 and nothing else is revoked.
     */
    static final Duration ROTATION_GRACE_PERIOD = Duration.ofSeconds(30);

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

    /**
     * Exchanges a refresh token for a new one. Only one caller can ever rotate a given token: the
     * revocation is a conditional update, so a concurrent second request loses cleanly (401) instead
     * of also getting a valid successor.
     */
    @Transactional(dontRollbackOn = TokenReuseDetectedException.class)
    public RotatedToken validateAndRotate(String rawToken) {
        RefreshToken token = repository.findByTokenHash(TokenUtils.hash(rawToken))
                .orElseThrow(() -> new InvalidTokenException("Refresh token not recognised"));

        Instant now = Instant.now();

        if (token.getRevokedAt() != null) {
            rejectRevoked(token, now);
        }

        if (token.getExpiresAt().isBefore(now)) {
            throw new InvalidTokenException("Refresh token expired");
        }

        int revoked = repository.revokeIfActive(token.getId(), now, RevocationReason.ROTATED);
        if (revoked == 0) {
            // a concurrent request with the same token rotated it between our read and our update:
            // the same benign race as the grace window, so reject without revoking anything else
            throw new InvalidTokenException("Refresh token was just used");
        }

        return new RotatedToken(token.getUserId(), issue(token.getUserId()));
    }

    /** Always throws. Decides whether a revoked token is a benign leftover or a sign of theft. */
    private void rejectRevoked(RefreshToken token, Instant now) {
        RevocationReason reason = token.getRevokedReason();

        if (reason == RevocationReason.ROTATED
                && token.getRevokedAt().isAfter(now.minus(ROTATION_GRACE_PERIOD))) {
            throw new InvalidTokenException("Refresh token was just used");
        }

        if (reason == RevocationReason.LOGOUT
                || reason == RevocationReason.PASSWORD_RESET
                || reason == RevocationReason.REUSE
                || reason == RevocationReason.DEACTIVATED
                || reason == RevocationReason.PASSWORD_CHANGED
                || reason == RevocationReason.SIGNED_OUT_ELSEWHERE) {
            // the session already ended deliberately (or was already shut down for reuse): nothing
            // left to protect by revoking again
            throw new InvalidTokenException("Refresh token has been revoked");
        }

        // rotated away outside the grace window, or revoked before reasons existed: someone is
        // replaying an old token, so end every session for this user
        revokeAllForUser(token.getUserId(), RevocationReason.REUSE);
        throw new TokenReuseDetectedException("Refresh token reuse detected");
    }

    /**
     * Ends one session (logout on this device): revokes the given refresh token only. Unknown or
     * already-revoked tokens are a no-op, so logout never fails.
     */
    @Transactional
    public void revoke(String rawToken) {
        repository.findByTokenHash(TokenUtils.hash(rawToken))
                .ifPresent(token -> repository.revokeIfActive(token.getId(), Instant.now(), RevocationReason.LOGOUT));
    }

    /**
     * Ends every active session for the user except the one holding {@code keepRawToken} (this
     * device), recording why. With no token to keep (no refresh cookie), it ends them all. The query
     * is scoped to the user, so another user's token can't be kept this way.
     */
    public void revokeAllForUserExcept(UUID userId, String keepRawToken, RevocationReason reason) {
        if (keepRawToken == null || keepRawToken.isBlank()) {
            revokeAllForUser(userId, reason);
            return;
        }
        repository.revokeAllForUserExcept(userId, TokenUtils.hash(keepRawToken), Instant.now(), reason);
    }

    /** Ends every active session for the user, recording why. */
    public void revokeAllForUser(UUID userId, RevocationReason reason) {
        repository.revokeAllForUser(userId, Instant.now(), reason);
    }

}
