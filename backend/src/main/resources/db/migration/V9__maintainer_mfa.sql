-- Two-factor sign-in (TOTP) for the maintainer. One row per enrolled (or enrolling) user.
--   secret_encrypted: AES-GCM (iv || ciphertext+tag), key from app.mfa.encryption-key
--   enabled_at:       NULL while setup is pending (scanned, not yet confirmed with a code)
--   last_used_step:   the 30-second step of the last accepted code, so a code can't be replayed
--   failed_attempts / locked_until: wrong codes in a row; 5 locks verification for 15 minutes
CREATE TABLE user_mfa (
    user_id UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_user_mfa PRIMARY KEY
        CONSTRAINT fk_user_mfa_user REFERENCES users(id) ON DELETE CASCADE,
    secret_encrypted VARBINARY(256) NOT NULL,
    enabled_at DATETIMEOFFSET(6) NULL,
    last_used_step BIGINT NULL,
    failed_attempts INT NOT NULL CONSTRAINT df_user_mfa_failed_attempts DEFAULT 0,
    locked_until DATETIMEOFFSET(6) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL CONSTRAINT df_user_mfa_created_at DEFAULT SYSDATETIMEOFFSET()
);

-- One-time recovery codes, stored as SHA-256 hashes (they're random, so a fast hash is fine)
CREATE TABLE mfa_recovery_codes (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_mfa_recovery_codes PRIMARY KEY DEFAULT NEWID(),
    user_id UNIQUEIDENTIFIER NOT NULL
        CONSTRAINT fk_mfa_recovery_codes_user REFERENCES users(id) ON DELETE CASCADE,
    code_hash NVARCHAR(64) NOT NULL,
    used_at DATETIMEOFFSET(6) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL CONSTRAINT df_mfa_recovery_codes_created_at DEFAULT SYSDATETIMEOFFSET()
);
CREATE INDEX idx_mfa_recovery_codes_user_id ON mfa_recovery_codes(user_id);
