package com.deli.backend.common.factory.auth;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.auth.TokenUtils;
import com.deli.backend.auth.mfa.MfaRecoveryCodeRepository;
import com.deli.backend.auth.mfa.MfaSecretCipher;
import com.deli.backend.auth.mfa.Totp;
import com.deli.backend.auth.mfa.UserMfaRepository;
import com.deli.backend.auth.mfa.entities.MfaRecoveryCode;
import com.deli.backend.auth.mfa.entities.UserMfa;

/**
 * Two-factor enrolment for tests. {@link #enrol} gives a user TOTP with a known secret (encrypted
 * like the real thing), so tests can compute valid codes with {@link #currentCode}.
 */
@Component
@Profile("test")
public class UserMfaFactory {

    private final UserMfaRepository mfaRepository;
    private final MfaRecoveryCodeRepository recoveryRepository;
    private final MfaSecretCipher cipher;
    private final SecureRandom random = new SecureRandom();

    public UserMfaFactory(UserMfaRepository mfaRepository, MfaRecoveryCodeRepository recoveryRepository,
            MfaSecretCipher cipher) {
        this.mfaRepository = mfaRepository;
        this.recoveryRepository = recoveryRepository;
        this.cipher = cipher;
    }

    /** Enrols the user (confirmed) and returns the raw secret. */
    public byte[] enrol(UUID userId) {
        byte[] secret = new byte[20];
        random.nextBytes(secret);
        UserMfa mfa = new UserMfa(userId, cipher.encrypt(secret));
        mfa.setEnabledAt(Instant.now());
        mfaRepository.saveAndFlush(mfa);
        return secret;
    }

    /** Stores a recovery code (as its hash) and returns it as shown to the user, "abcde-fghij". */
    public String addRecoveryCode(UUID userId, String raw10) {
        recoveryRepository.saveAndFlush(new MfaRecoveryCode(userId, TokenUtils.hash(raw10)));
        return raw10.substring(0, 5) + "-" + raw10.substring(5);
    }

    public static String currentCode(byte[] secret) {
        return Totp.code(secret, Totp.step(Instant.now()));
    }

    /** A valid-looking code that isn't the current one (or either neighbour). */
    public static String wrongCode(byte[] secret) {
        long now = Totp.step(Instant.now());
        for (int candidate = 0;; candidate++) {
            String code = String.format("%06d", candidate);
            if (!code.equals(Totp.code(secret, now)) && !code.equals(Totp.code(secret, now - 1))
                    && !code.equals(Totp.code(secret, now + 1))) {
                return code;
            }
        }
    }

    public UserMfa find(UUID userId) {
        return mfaRepository.findById(userId).orElseThrow();
    }

    public long unusedRecoveryCodes(UUID userId) {
        return recoveryRepository.countByUserIdAndUsedAtIsNull(userId);
    }
}
