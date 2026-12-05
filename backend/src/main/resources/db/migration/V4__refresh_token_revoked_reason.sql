-- Why a refresh token was revoked, so /auth/refresh can tell benign cases (rotated a moment ago by a
-- concurrent request or a lost response, logged out, password reset) from genuine token reuse.
-- NULL for active tokens, and for rows revoked before this migration (treated as reuse, as before).
ALTER TABLE refresh_tokens ADD revoked_reason NVARCHAR(20) NULL
    CONSTRAINT ck_refresh_tokens_revoked_reason
        CHECK (revoked_reason IN ('ROTATED', 'LOGOUT', 'PASSWORD_RESET', 'REUSE'));
