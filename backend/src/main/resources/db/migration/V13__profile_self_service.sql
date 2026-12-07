-- Self-service profile (/users/me).
-- Changing your own password or recovery email needs the current password. Five wrong ones in a row
-- lock those checks for 15 minutes (like two-factor codes), so a stolen session can't guess it.
ALTER TABLE users ADD password_failed_attempts INT NOT NULL
    CONSTRAINT df_users_password_failed_attempts DEFAULT 0;
ALTER TABLE users ADD password_locked_until DATETIMEOFFSET(6) NULL;
GO

-- Two new reasons a session ends: the owner changed their password (every other session ends), or
-- chose "sign out everywhere else".
ALTER TABLE refresh_tokens DROP CONSTRAINT ck_refresh_tokens_revoked_reason;
ALTER TABLE refresh_tokens ADD CONSTRAINT ck_refresh_tokens_revoked_reason
    CHECK (revoked_reason IN ('ROTATED', 'LOGOUT', 'PASSWORD_RESET', 'REUSE', 'DEACTIVATED',
        'PASSWORD_CHANGED', 'SIGNED_OUT_ELSEWHERE'));
