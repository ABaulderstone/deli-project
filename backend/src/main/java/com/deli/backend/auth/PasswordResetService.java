package com.deli.backend.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.deli.backend.auth.dtos.ForgotPasswordRequest;
import com.deli.backend.auth.dtos.ResetPasswordRequest;
import com.deli.backend.auth.entities.PasswordResetToken;
import com.deli.backend.common.EmailService;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.user.UserService;
import com.deli.backend.user.entities.User;

@Service
public class PasswordResetService {

    private static final Duration TOKEN_TTL = Duration.ofMinutes(30);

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
            String destinationEmail = data.useRecoveryEmail() && user.getRecoveryEmail() != null
                    ? user.getRecoveryEmail()
                    : user.getEmail();

            String rawToken = TokenUtils.generateSecureToken();

            PasswordResetToken resetToken = new PasswordResetToken();
            resetToken.setUserId(user.getId());
            resetToken.setTokenHash(TokenUtils.hash(rawToken));
            resetToken.setExpiresAt(Instant.now().plus(TOKEN_TTL));
            resetToken.setCreatedAt(Instant.now());
            tokenRepository.save(resetToken);

            emailService.sendPasswordResetEmail(destinationEmail, rawToken);
        });

    }

    public void resetPassword(ResetPasswordRequest data) {
        PasswordResetToken token = tokenRepository.findByTokenHash(TokenUtils.hash(data.token()))
                .orElseThrow(() -> new InvalidTokenException("Invalid or expired reset token"));

        if (token.getUsedAt() != null || token.getExpiresAt().isBefore(Instant.now())) {
            throw new InvalidTokenException("Invalid or expired reset token");
        }

        User user = userService.resetPassword(token.getUserId(), data.newPassword());

        token.setUsedAt(Instant.now());
        tokenRepository.save(token);

        // a password reset is a strong compromise-response signal — kill all existing
        // sessions
        refreshTokenService.revokeAllForUser(user.getId());
    }

}
