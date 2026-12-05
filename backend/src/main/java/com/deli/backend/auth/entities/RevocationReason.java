package com.deli.backend.auth.entities;

/**
 * Why a refresh token was revoked. Stored as text in {@code refresh_tokens.revoked_reason} (values
 * are fixed by a CHECK constraint in V4, so add new ones in a migration too).
 */
public enum RevocationReason {
    /** Replaced by a new token on a successful /auth/refresh. */
    ROTATED,
    /** The user logged out on this device. */
    LOGOUT,
    /** Every session ended because the password was reset. */
    PASSWORD_RESET,
    /** Every session ended because a rotated-away token was presented again (possible theft). */
    REUSE
}
