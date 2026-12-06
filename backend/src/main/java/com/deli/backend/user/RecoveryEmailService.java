package com.deli.backend.user;

import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.auth.TokenUtils;
import com.deli.backend.common.EmailService;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.user.entities.RecoveryEmailToken;
import com.deli.backend.user.entities.User;

/**
 * Confirming recovery emails. Whoever sets a recovery email (an admin, usually) may mistype it, and
 * "Forgot password?" can send a reset link there, so it's only used once its owner has followed a
 * link emailed to it. Changing the address un-confirms it ({@link User#setRecoveryEmail}).
 */
@Service
public class RecoveryEmailService {

    static final Duration TOKEN_TTL = Duration.ofDays(3);

    private final RecoveryEmailTokenRepository tokens;
    private final UserRepository users;
    private final EmailService emailService;

    public RecoveryEmailService(RecoveryEmailTokenRepository tokens, UserRepository users,
            EmailService emailService) {
        this.tokens = tokens;
        this.users = users;
        this.emailService = emailService;
    }

    /** Emails a confirmation link (valid 3 days) to the account's current recovery email. */
    public void sendConfirmation(User user) {
        String address = user.getRecoveryEmail();
        if (address == null) {
            throw new IllegalStateException("User " + user.getId() + " has no recovery email to confirm");
        }
        String rawToken = TokenUtils.generateSecureToken();
        tokens.save(new RecoveryEmailToken(user.getId(), address, TokenUtils.hash(rawToken),
                Instant.now().plus(TOKEN_TTL)));
        emailService.sendRecoveryEmailConfirmation(address, user.getName(), rawToken);
    }

    /**
     * Follows a confirmation link. Refused ({@code 401 invalid-token}) if it's unknown, used, expired,
     * or the account's recovery email is no longer the address it was sent to.
     */
    @Transactional
    public void confirm(String rawToken) {
        RecoveryEmailToken token = tokens.findByTokenHash(TokenUtils.hash(rawToken)).orElseThrow(this::invalid);
        Instant now = Instant.now();
        if (token.getUsedAt() != null || token.getExpiresAt().isBefore(now)) {
            throw invalid();
        }
        User user = users.findForUpdate(token.getUserId()).orElseThrow(this::invalid);
        if (user.getRecoveryEmail() == null || !user.getRecoveryEmail().equalsIgnoreCase(token.getEmail())) {
            throw invalid();
        }
        user.setRecoveryEmailVerifiedAt(now);
        token.setUsedAt(now);
    }

    private InvalidTokenException invalid() {
        return new InvalidTokenException("Invalid or expired confirmation link");
    }
}
