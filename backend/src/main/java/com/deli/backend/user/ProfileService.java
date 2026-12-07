package com.deli.backend.user;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.auth.RefreshTokenService;
import com.deli.backend.auth.entities.RevocationReason;
import com.deli.backend.common.EmailService;
import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.ForbiddenException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.common.exceptions.TooManyAttemptsException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.user.dtos.ChangePasswordRequest;
import com.deli.backend.user.dtos.UpdateProfileRequest;
import com.deli.backend.user.dtos.UpdateRecoveryEmailRequest;
import com.deli.backend.user.entities.User;

/**
 * Self-service for the signed-in user ({@code /users/me}), whatever their role.
 *
 * <ul>
 * <li><b>Re-authentication:</b> changing the password or the recovery email needs the current
 * password, so a stolen session (a borrowed laptop, a copied cookie) can't make the takeover
 * permanent. Five wrong ones in a row lock those checks for 15 minutes; the count survives the
 * failed request ({@code noRollbackFor}) and the user row is locked while checking.</li>
 * <li><b>Notices:</b> both changes email the sign-in address, so the owner hears about a change
 * they didn't make.</li>
 * <li><b>Sessions:</b> a password change, and "sign out everywhere else", end every session except
 * this device's (the refresh token in the request's cookie).</li>
 * <li>A deactivated account (whose access token can live up to 15 minutes) can't change anything:
 * 403.</li>
 * </ul>
 */
@Service
public class ProfileService {

    static final int MAX_FAILED_ATTEMPTS = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UserRepository repo;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokens;
    private final RecoveryEmailService recoveryEmails;
    private final EmailService emailService;
    private final Clock clock;

    public ProfileService(UserRepository repo, PasswordEncoder passwordEncoder, RefreshTokenService refreshTokens,
            RecoveryEmailService recoveryEmails, EmailService emailService, Clock clock) {
        this.repo = repo;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokens = refreshTokens;
        this.recoveryEmails = recoveryEmails;
        this.emailService = emailService;
        this.clock = clock;
    }

    @Transactional
    public User updateName(UUID userId, UpdateProfileRequest data) {
        User user = lockActive(userId);
        user.setName(data.name());
        return repo.saveAndFlush(user);
    }

    /**
     * Sets a new password after checking the current one, ends every other session and emails a
     * notice. The new password must differ from the current one (400 on {@code newPassword}).
     */
    @Transactional(noRollbackFor = { ValidationException.class, TooManyAttemptsException.class })
    public void changePassword(UUID userId, String currentRefreshToken, ChangePasswordRequest data) {
        User user = lockActive(userId);
        checkCurrentPassword(user, data.currentPassword());
        if (passwordEncoder.matches(data.newPassword(), user.getPasswordHash())) {
            throw new ValidationException(
                    Map.of("newPassword", List.of("must be different from your current password")));
        }

        user.setPasswordHash(passwordEncoder.encode(data.newPassword()));
        user.setPasswordSetAt(clock.instant());
        repo.saveAndFlush(user);
        refreshTokens.revokeAllForUserExcept(userId, currentRefreshToken, RevocationReason.PASSWORD_CHANGED);
        emailService.sendPasswordChangedNotice(user.getEmail(), user.getName());
    }

    /**
     * Sets, changes or (blank) removes the recovery email after checking the current password. A new
     * address starts unconfirmed and gets a confirmation link (as when an admin sets it); any change
     * emails a notice to the sign-in address. Re-sending the current address (ignoring case) changes
     * nothing and sends nothing.
     */
    @Transactional(noRollbackFor = { ValidationException.class, TooManyAttemptsException.class })
    public User updateRecoveryEmail(UUID userId, UpdateRecoveryEmailRequest data) {
        User user = lockActive(userId);
        checkCurrentPassword(user, data.currentPassword());

        String recoveryEmail = data.recoveryEmail().isEmpty() ? null : data.recoveryEmail();
        if (recoveryEmail != null && recoveryEmail.equalsIgnoreCase(user.getEmail())) {
            throw new ValidationException(Map.of("recoveryEmail", List.of("must be different from the sign-in email")));
        }
        boolean unchanged = recoveryEmail == null ? user.getRecoveryEmail() == null
                : recoveryEmail.equalsIgnoreCase(user.getRecoveryEmail());
        if (unchanged) {
            return user;
        }

        user.setRecoveryEmail(recoveryEmail); // a new address starts unconfirmed
        repo.saveAndFlush(user);
        if (recoveryEmail != null) {
            recoveryEmails.sendConfirmation(user);
        }
        emailService.sendRecoveryEmailChangedNotice(user.getEmail(), user.getName(), recoveryEmail);
        return user;
    }

    /** A fresh confirmation link for your recovery email: 409 if there's none or it's already confirmed. */
    @Transactional
    public void resendRecoveryEmailConfirmation(UUID userId) {
        User user = lockActive(userId);
        if (user.getRecoveryEmail() == null) {
            throw new ConflictException("You don't have a recovery email.");
        }
        if (user.isRecoveryEmailVerified()) {
            throw new ConflictException("Your recovery email is already confirmed.");
        }
        recoveryEmails.sendConfirmation(user);
    }

    /** Ends every session except this device's. */
    @Transactional
    public void signOutOtherSessions(UUID userId, String currentRefreshToken) {
        lockActive(userId);
        refreshTokens.revokeAllForUserExcept(userId, currentRefreshToken, RevocationReason.SIGNED_OUT_ELSEWHERE);
    }

    private User lockActive(UUID userId) {
        User user = repo.findForUpdate(userId).orElseThrow(() -> new NotFoundException("User not found"));
        if (!user.isActive()) {
            throw new ForbiddenException("This account is deactivated");
        }
        return user;
    }

    /** 429 while locked; a wrong password is a 400 on {@code currentPassword}, and the fifth in a row locks. */
    private void checkCurrentPassword(User user, String currentPassword) {
        Instant now = clock.instant();
        Instant lockedUntil = user.getPasswordLockedUntil();
        if (lockedUntil != null && now.isBefore(lockedUntil)) {
            long minutes = Math.max(1, (Duration.between(now, lockedUntil).toSeconds() + 59) / 60); // round up
            throw new TooManyAttemptsException("Too many wrong passwords. Try again in " + minutes
                    + (minutes == 1 ? " minute." : " minutes."));
        }

        if (passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            user.setPasswordFailedAttempts(0);
            user.setPasswordLockedUntil(null);
            return;
        }

        int failures = user.getPasswordFailedAttempts() + 1;
        if (failures >= MAX_FAILED_ATTEMPTS) {
            user.setPasswordFailedAttempts(0);
            user.setPasswordLockedUntil(now.plus(LOCK_DURATION));
            repo.saveAndFlush(user);
            throw new TooManyAttemptsException(
                    "Too many wrong passwords. Try again in " + LOCK_DURATION.toMinutes() + " minutes.");
        }
        user.setPasswordFailedAttempts(failures);
        user.setPasswordLockedUntil(null);
        repo.saveAndFlush(user);
        throw new ValidationException(Map.of("currentPassword", List.of("That isn't your current password.")));
    }
}
