-- User management (invites, deactivation).
-- password_set_at: NULL while an invite is pending (the account has a random, unusable password
-- until its owner follows the emailed link). Existing accounts chose their passwords already.
ALTER TABLE users ADD password_set_at DATETIMEOFFSET(6) NULL;
GO
UPDATE users SET password_set_at = created_at;
GO
-- deactivating a user revokes their refresh tokens with a reason of its own
ALTER TABLE refresh_tokens DROP CONSTRAINT ck_refresh_tokens_revoked_reason;
ALTER TABLE refresh_tokens ADD CONSTRAINT ck_refresh_tokens_revoked_reason
    CHECK (revoked_reason IN ('ROTATED', 'LOGOUT', 'PASSWORD_RESET', 'REUSE', 'DEACTIVATED'));
