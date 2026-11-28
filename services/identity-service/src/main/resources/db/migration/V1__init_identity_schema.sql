CREATE SCHEMA IF NOT EXISTS identity;

CREATE TABLE IF NOT EXISTS identity.user_profile (
    id UUID PRIMARY KEY,
    directory_dn VARCHAR(512) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    display_name VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS identity.role_assignment (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES identity.user_profile(id) ON DELETE CASCADE,
    role VARCHAR(64) NOT NULL,
    granted_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    granted_by VARCHAR(255) NOT NULL,
    UNIQUE (user_id, role)
);

CREATE TABLE IF NOT EXISTS identity.refresh_token (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES identity.user_profile(id) ON DELETE CASCADE,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS identity.login_attempt (
    id UUID PRIMARY KEY,
    user_id UUID REFERENCES identity.user_profile(id) ON DELETE SET NULL,
    username VARCHAR(255) NOT NULL,
    succeeded BOOLEAN NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    source_ip VARCHAR(64)
);

CREATE INDEX IF NOT EXISTS idx_login_attempt_user_time
    ON identity.login_attempt (username, occurred_at DESC);

CREATE TABLE IF NOT EXISTS identity.outbox (
    id UUID PRIMARY KEY,
    topic VARCHAR(255) NOT NULL,
    message_key VARCHAR(255) NOT NULL,
    payload JSONB NOT NULL,
    headers JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    published_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_outbox_unpublished
    ON identity.outbox (created_at ASC)
    WHERE published_at IS NULL;

CREATE TABLE IF NOT EXISTS identity.processed_message (
    message_id VARCHAR(255) PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);