-- V1: users, Google sign-in accounts, and refresh tokens (SDS 6.2).

CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100),                        -- NULL for Google-only accounts
    handle        VARCHAR(20) UNIQUE,                   -- NULL until chosen after first Google sign-in
    display_name  VARCHAR(50)  NOT NULL,
    bio           VARCHAR(300),
    avatar_key    VARCHAR(200),
    time_zone     VARCHAR(50)  NOT NULL DEFAULT 'UTC',  -- IANA zone from the browser at sign-up
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_handle_format CHECK (handle ~ '^[a-z0-9_]{3,20}$')
);

CREATE TABLE oauth_accounts (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id          BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    provider         VARCHAR(20)  NOT NULL,             -- 'GOOGLE'
    provider_user_id VARCHAR(100) NOT NULL,             -- OIDC "sub"
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (provider, provider_user_id)
);

CREATE INDEX idx_oauth_accounts_user ON oauth_accounts (user_id);

CREATE TABLE refresh_tokens (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    family_id  UUID        NOT NULL,                    -- all rotations of one sign-in
    token_hash CHAR(64)    NOT NULL UNIQUE,             -- SHA-256, hex
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,                             -- set when rotated
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_refresh_tokens_family ON refresh_tokens (family_id);
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);
