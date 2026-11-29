CREATE TABLE users (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_users PRIMARY KEY DEFAULT NEWID(),
    email NVARCHAR(255) NOT NULL CONSTRAINT uq_users_email UNIQUE,
    recovery_email NVARCHAR(255),
    password_hash NVARCHAR(255) NOT NULL,
    name NVARCHAR(255) NOT NULL,
    role NVARCHAR(50) NOT NULL,
    active BIT NOT NULL DEFAULT 1,
    created_at DATETIMEOFFSET(6) NOT NULL DEFAULT SYSDATETIMEOFFSET()
);

CREATE TABLE password_reset_tokens (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_password_reset_tokens PRIMARY KEY DEFAULT NEWID(),
    user_id UNIQUEIDENTIFIER NOT NULL CONSTRAINT fk_password_reset_tokens_user REFERENCES users(id) ON DELETE CASCADE,
    token_hash NVARCHAR(255) NOT NULL CONSTRAINT uq_password_reset_tokens_token_hash UNIQUE,
    expires_at DATETIMEOFFSET(6) NOT NULL,
    used_at DATETIMEOFFSET(6),
    created_at DATETIMEOFFSET(6) NOT NULL DEFAULT SYSDATETIMEOFFSET()
);

CREATE TABLE refresh_tokens (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_refresh_tokens PRIMARY KEY DEFAULT NEWID(),
    user_id UNIQUEIDENTIFIER NOT NULL CONSTRAINT fk_refresh_tokens_user REFERENCES users(id) ON DELETE CASCADE,
    token_hash NVARCHAR(255) NOT NULL CONSTRAINT uq_refresh_tokens_token_hash UNIQUE,
    expires_at DATETIMEOFFSET(6) NOT NULL,
    revoked_at DATETIMEOFFSET(6),
    created_at DATETIMEOFFSET(6) NOT NULL DEFAULT SYSDATETIMEOFFSET()
);

CREATE INDEX idx_password_reset_tokens_user_id ON password_reset_tokens(user_id);
CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens(user_id);
