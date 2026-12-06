package com.deli.backend.auth.mfa;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.auth.TokenUtils;
import com.deli.backend.auth.mfa.entities.MfaRecoveryCode;
import com.deli.backend.auth.mfa.entities.UserMfa;
import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.common.exceptions.TooManyAttemptsException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.user.entities.User;

/**
 * Two-factor sign-in with TOTP (authenticator-app codes). Used for the maintainer only.
 *
 * <ul>
 * <li><b>Setup:</b> {@link #beginSetup} makes a secret (stored encrypted, pending) and returns it
 * as an {@code otpauth://} URI for a QR code. {@link #confirmSetup} switches it on once a code
 * from the app matches, and returns one-time recovery codes.</li>
 * <li><b>Sign-in:</b> {@link #verify} accepts a current code (the previous and next 30-second step
 * too, for clock drift) or an unused recovery code. A code at or before the last accepted step is
 * refused, so a code can't be replayed.</li>
 * <li><b>Guessing:</b> five wrong codes in a row lock checks for 15 minutes. The counter is kept
 * even though the request fails ({@code noRollbackFor}), and the row is locked while it's
 * checked, so parallel guesses can't race the count.</li>
 * <li><b>Dev:</b> in the dev profile only, {@link DevMfaCode} may also accept a fixed code.</li>
 * </ul>
 */
@Service
public class MfaService {

    static final int MAX_FAILED_ATTEMPTS = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);
    static final int RECOVERY_CODE_COUNT = 10;
    private static final int SECRET_BYTES = 20; // 160 bits, as RFC 4226 recommends

    private final UserMfaRepository mfaRepo;
    private final MfaRecoveryCodeRepository recoveryRepo;
    private final MfaSecretCipher cipher;
    private final MfaProperties properties;
    private final Clock clock;
    private final ObjectProvider<DevMfaCode> devCode;
    private final SecureRandom random = new SecureRandom();

    public MfaService(UserMfaRepository mfaRepo, MfaRecoveryCodeRepository recoveryRepo, MfaSecretCipher cipher,
            MfaProperties properties, Clock clock, ObjectProvider<DevMfaCode> devCode) {
        this.mfaRepo = mfaRepo;
        this.recoveryRepo = recoveryRepo;
        this.cipher = cipher;
        this.properties = properties;
        this.clock = clock;
        this.devCode = devCode;
    }

    /** The secret (base32, for typing in) and the same as an {@code otpauth://} URI (for a QR code). */
    public record Setup(String secret, String otpauthUri) {
    }

    public boolean isEnabled(UUID userId) {
        return mfaRepo.findById(userId).map(UserMfa::isEnabled).orElse(false);
    }

    /** Starts (or restarts) setup with a new secret. Refused once two-factor is on. */
    @Transactional
    public Setup beginSetup(User user) {
        UserMfa mfa = mfaRepo.findForUpdate(user.getId()).orElse(null);
        if (mfa != null && mfa.isEnabled()) {
            throw new ConflictException("Two-factor sign-in is already set up for this account");
        }
        byte[] secret = new byte[SECRET_BYTES];
        random.nextBytes(secret);
        if (mfa == null) {
            mfa = new UserMfa(user.getId(), cipher.encrypt(secret));
        } else {
            mfa.setSecretEncrypted(cipher.encrypt(secret));
            mfa.setFailedAttempts(0);
            mfa.setLockedUntil(null);
        }
        mfaRepo.save(mfa);
        String encoded = Base32.encode(secret);
        return new Setup(encoded, otpauthUri(user.getEmail(), encoded));
    }

    /** Turns two-factor on once a code from the app matches. Returns the recovery codes (shown once). */
    @Transactional(noRollbackFor = { ValidationException.class, TooManyAttemptsException.class })
    public List<String> confirmSetup(User user, String code) {
        UserMfa mfa = mfaRepo.findForUpdate(user.getId()).filter(m -> !m.isEnabled())
                .orElseThrow(() -> new ConflictException("There's no two-factor setup to confirm. Start again."));
        checkNotLocked(mfa);
        Optional<Long> step = totpStep(mfa, code);
        if (step.isEmpty() && !devCodeMatches(code)) {
            throw recordFailure(mfa);
        }
        mfa.setEnabledAt(clock.instant());
        step.ifPresent(mfa::setLastUsedStep);
        mfa.setFailedAttempts(0);
        return issueRecoveryCodes(user.getId());
    }

    /** The second sign-in step. Throws if the code (or recovery code) isn't accepted. */
    @Transactional(noRollbackFor = { ValidationException.class, TooManyAttemptsException.class })
    public void verify(User user, String code) {
        UserMfa mfa = mfaRepo.findForUpdate(user.getId()).filter(UserMfa::isEnabled)
                .orElseThrow(() -> new InvalidTokenException("Two-factor sign-in isn't set up. Sign in again."));
        checkNotLocked(mfa);

        Optional<Long> step = totpStep(mfa, code);
        boolean accepted = step.isPresent() || devCodeMatches(code) || useRecoveryCode(user.getId(), code);
        if (!accepted) {
            throw recordFailure(mfa);
        }
        step.ifPresent(mfa::setLastUsedStep);
        mfa.setFailedAttempts(0);
        mfa.setLockedUntil(null);
    }

    /** Enrols a user with a known secret, already confirmed. For the dev seeder. */
    @Transactional
    public void enableWithSecret(UUID userId, byte[] secret) {
        if (mfaRepo.existsById(userId)) {
            return;
        }
        UserMfa mfa = new UserMfa(userId, cipher.encrypt(secret));
        mfa.setEnabledAt(clock.instant());
        mfaRepo.save(mfa);
    }

    /** The step a 6-digit code matches (now, or one step either side), if it's newer than the last used. */
    private Optional<Long> totpStep(UserMfa mfa, String code) {
        String digits = code == null ? "" : code.replace(" ", "");
        if (!digits.matches("\\d{" + Totp.DIGITS + "}")) {
            return Optional.empty();
        }
        byte[] secret = cipher.decrypt(mfa.getSecretEncrypted());
        long now = Totp.step(clock.instant());
        Long lastUsed = mfa.getLastUsedStep();
        for (long step = now - 1; step <= now + 1; step++) {
            if (lastUsed != null && step <= lastUsed) {
                continue;
            }
            if (MessageDigest.isEqual(Totp.code(secret, step).getBytes(StandardCharsets.US_ASCII),
                    digits.getBytes(StandardCharsets.US_ASCII))) {
                return Optional.of(step);
            }
        }
        return Optional.empty();
    }

    private boolean devCodeMatches(String code) {
        DevMfaCode dev = devCode.getIfAvailable();
        return dev != null && dev.matches(code);
    }

    private boolean useRecoveryCode(UUID userId, String code) {
        String normalised = normaliseRecoveryCode(code);
        if (normalised.length() != 10) {
            return false;
        }
        return recoveryRepo.findByUserIdAndCodeHashAndUsedAtIsNull(userId, TokenUtils.hash(normalised))
                .map(recovery -> {
                    recovery.setUsedAt(clock.instant());
                    return true;
                })
                .orElse(false);
    }

    private List<String> issueRecoveryCodes(UUID userId) {
        recoveryRepo.deleteByUserId(userId);
        List<String> codes = new ArrayList<>(RECOVERY_CODE_COUNT);
        for (int i = 0; i < RECOVERY_CODE_COUNT; i++) {
            byte[] bytes = new byte[7];
            random.nextBytes(bytes);
            String raw = Base32.encode(bytes).substring(0, 10).toLowerCase(Locale.ROOT);
            recoveryRepo.save(new MfaRecoveryCode(userId, TokenUtils.hash(raw)));
            codes.add(raw.substring(0, 5) + "-" + raw.substring(5));
        }
        return codes;
    }

    /** Recovery codes are shown as "abcde-fghij"; accept them with or without the dash, in any case. */
    static String normaliseRecoveryCode(String code) {
        return code == null ? "" : code.replace("-", "").replace(" ", "").toLowerCase(Locale.ROOT);
    }

    private void checkNotLocked(UserMfa mfa) {
        Instant lockedUntil = mfa.getLockedUntil();
        if (lockedUntil == null) {
            return;
        }
        Instant now = clock.instant();
        if (now.isBefore(lockedUntil)) {
            long minutes = Math.max(1, (Duration.between(now, lockedUntil).toSeconds() + 59) / 60); // round up
            throw new TooManyAttemptsException("Too many wrong codes. Try again in " + minutes
                    + (minutes == 1 ? " minute." : " minutes."));
        }
        mfa.setLockedUntil(null);
    }

    /** Counts a wrong code; the fifth in a row locks checks. Returns the exception to throw. */
    private RuntimeException recordFailure(UserMfa mfa) {
        int failures = mfa.getFailedAttempts() + 1;
        if (failures >= MAX_FAILED_ATTEMPTS) {
            mfa.setFailedAttempts(0);
            mfa.setLockedUntil(clock.instant().plus(LOCK_DURATION));
            return new TooManyAttemptsException(
                    "Too many wrong codes. Try again in " + LOCK_DURATION.toMinutes() + " minutes.");
        }
        mfa.setFailedAttempts(failures);
        return new ValidationException(Map.of("code",
                List.of("That code didn't work. Check your authenticator app and try again.")));
    }

    private String otpauthUri(String email, String secret) {
        String issuer = properties.issuer();
        String label = encode(issuer + ":" + email);
        return "otpauth://totp/" + label + "?secret=" + secret + "&issuer=" + encode(issuer)
                + "&algorithm=SHA1&digits=" + Totp.DIGITS + "&period=" + Totp.PERIOD_SECONDS;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
