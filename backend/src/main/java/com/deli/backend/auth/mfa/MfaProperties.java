package com.deli.backend.auth.mfa;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * Two-factor sign-in for the maintainer ({@code app.mfa.*}), validated at startup.
 *
 * <ul>
 * <li>{@code encryptionKey}: base64 of 32 random bytes (AES-256). TOTP secrets must be readable to
 * check codes, so they're encrypted at rest with this, not hashed. Prod: {@code MFA_ENCRYPTION_KEY},
 * required. Changing it makes every enrolled secret unreadable (the maintainer re-enrols).</li>
 * <li>{@code issuer}: the name authenticator apps show next to the account.</li>
 * <li>{@code devCode}: <b>dev profile only.</b> A fixed code accepted alongside real ones
 * ({@link DevMfaCode}). Any other profile refuses to start if it's set ({@link DevMfaCodeGuard}).</li>
 * </ul>
 */
@Validated
@ConfigurationProperties("app.mfa")
public record MfaProperties(
        @NotBlank String encryptionKey,
        @DefaultValue("Deli CRM") @NotBlank String issuer,
        String devCode) {
}
