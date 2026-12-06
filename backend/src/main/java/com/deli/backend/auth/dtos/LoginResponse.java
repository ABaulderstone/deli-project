package com.deli.backend.auth.dtos;

/**
 * What {@code POST /auth/login} (and the two-factor steps) did:
 * <ul>
 * <li>{@code SIGNED_IN}: session cookies are set.</li>
 * <li>{@code MFA_REQUIRED}: the password was right; send a code to {@code POST /auth/mfa/verify}.</li>
 * <li>{@code MFA_SETUP_REQUIRED}: the password was right, but this account must set up two-factor
 * first ({@code POST /auth/mfa/setup}, then {@code /confirm}).</li>
 * </ul>
 * Only the maintainer ever gets the last two.
 */
public record LoginResponse(Status status) {

    public enum Status {
        SIGNED_IN, MFA_REQUIRED, MFA_SETUP_REQUIRED
    }

    public static LoginResponse of(Status status) {
        return new LoginResponse(status);
    }
}
