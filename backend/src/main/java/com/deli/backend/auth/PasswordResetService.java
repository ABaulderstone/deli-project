package com.deli.backend.auth;

import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Service;

import com.deli.backend.auth.dtos.ForgotPasswordRequest;
import com.deli.backend.auth.dtos.ResetPasswordRequest;
import com.deli.backend.auth.entities.PasswordResetToken;
import com.deli.backend.auth.entities.RevocationReason;
import com.deli.backend.common.EmailService;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.user.UserService;
import com.deli.backend.user.entities.User;

import jakarta.transaction.Transactional;

@Service
public class PasswordResetService {

    private static final Duration TOKEN_TTL = Duration.ofMinutes(30);
    static final Duration INVITE_TTL = Duration.ofDays(3);

    private final UserService userService;
    private final PasswordResetTokenRepository tokenRepository;
    private final EmailService emailService;
    private final RefreshTokenService refreshTokenService;

    public PasswordResetService(UserService userService, PasswordResetTokenRepository tokenRepository,
            EmailService emailService, RefreshTokenService refreshTokenService) {
        this.userService = userService;
        this.tokenRepository = tokenRepository;
        this.emailService = emailService;
        this.refreshTokenService = refreshTokenService;
    }

    public void requestReset(ForgotPasswordRequest data) {
        userService.findByEmail(data.email()).ifPresent(user -> {
            // only a confirmed recovery email: an unconfirmed one may be a typo, or someone else's
            String destinationEmail = data.useRecoveryEmail() && user.isRecoveryEmailVerified()
                    ? user.getRecoveryEmail()
                    : user.getEmail();
            emailService.sendPasswordResetEmail(destinationEmail, issueToken(user, TOKEN_TTL));
        });
    }

    /** A reset link to the account's own email, sent on someone else's behalf (user management). */
    public void sendResetFor(User user) {
        emailService.sendPasswordResetEmail(user.getEmail(), issueToken(user, TOKEN_TTL));
    }

    /** The invite email: a longer-lived link that sets the account's first password. */
    public void sendInvite(User user) {
        emailService.sendInviteEmail(user.getEmail(), user.getName(), issueToken(user, INVITE_TTL));
    }

    /** Stores the token's hash (single use, expiring) and returns the raw token for the link. */
    private String issueToken(User user, Duration ttl) {
        String rawToken = TokenUtils.generateSecureToken();
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUserId(user.getId());
        resetToken.setTokenHash(TokenUtils.hash(rawToken));
        resetToken.setExpiresAt(Instant.now().plus(ttl));
        resetToken.setCreatedAt(Instant.now());
        tokenRepository.save(resetToken);
        return rawToken;
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest data) {
        PasswordResetToken token = tokenRepository.findByTokenHash(TokenUtils.hash(data.token()))
                .orElseThrow(() -> new InvalidTokenException());

        if (token.getUsedAt() != null || token.getExpiresAt().isBefore(Instant.now())) {
            throw new InvalidTokenException();
        }

        try {
            User user = userService.resetPassword(token.getUserId(), data.newPassword());
            token.setUsedAt(Instant.now());
            tokenRepository.save(token);

            // a password reset is a strong compromise-response signal — kill all existing
            // sessions
            refreshTokenService.revokeAllForUser(user.getId(), RevocationReason.PASSWORD_RESET);
        } catch (NotFoundException e) {
            throw new InvalidTokenException();

        }
    }
}
