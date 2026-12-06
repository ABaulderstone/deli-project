package com.deli.backend.auth.mfa.dtos;

/**
 * For the authenticator app: {@code otpauthUri} to draw as a QR code (the CRM draws it itself, so
 * the secret never goes to a third party), and {@code secret} (base32) to type in instead.
 */
public record MfaSetupResponse(String secret, String otpauthUri) {
}
