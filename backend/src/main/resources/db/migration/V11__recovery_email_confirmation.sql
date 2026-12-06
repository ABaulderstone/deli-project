-- Recovery emails must be confirmed before "Forgot password?" sends a reset link to them.
-- recovery_email_verified_at: NULL until the owner follows the emailed link (existing recovery
-- emails start unconfirmed). Cleared whenever the recovery email changes.
ALTER TABLE users ADD recovery_email_verified_at DATETIMEOFFSET(6) NULL;
GO

-- One row per confirmation email sent. `email` is the address the link was sent to: the link only
-- confirms the account's recovery email while it's still that address.
CREATE TABLE recovery_email_tokens (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_recovery_email_tokens PRIMARY KEY DEFAULT NEWID(),
    user_id UNIQUEIDENTIFIER NOT NULL
        CONSTRAINT fk_recovery_email_tokens_user REFERENCES users(id) ON DELETE CASCADE,
    email NVARCHAR(255) NOT NULL,
    token_hash NVARCHAR(255) NOT NULL CONSTRAINT uq_recovery_email_tokens_token_hash UNIQUE,
    expires_at DATETIMEOFFSET(6) NOT NULL,
    used_at DATETIMEOFFSET(6) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL CONSTRAINT df_recovery_email_tokens_created_at DEFAULT SYSDATETIMEOFFSET()
);
CREATE INDEX idx_recovery_email_tokens_user_id ON recovery_email_tokens(user_id);
