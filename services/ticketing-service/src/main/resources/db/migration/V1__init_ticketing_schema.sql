CREATE SCHEMA IF NOT EXISTS ticketing;

CREATE TABLE IF NOT EXISTS ticketing.ticket_type (
    id UUID PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL,
    name VARCHAR(100) NOT NULL,
    price_cents BIGINT NOT NULL,
    currency VARCHAR(8) NOT NULL DEFAULT 'USD',
    quota_total INT NOT NULL,
    quantity_sold INT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS ticketing.ticket_order (
    id UUID PRIMARY KEY,
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    user_id UUID NOT NULL,
    user_email VARCHAR(255) NOT NULL,
    event_id VARCHAR(64) NOT NULL,
    ticket_type_id UUID NOT NULL REFERENCES ticketing.ticket_type(id),
    quantity INT NOT NULL,
    total_cents BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS ticketing.ticket (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL REFERENCES ticketing.ticket_order(id),
    event_id VARCHAR(64) NOT NULL,
    user_id UUID NOT NULL,
    ticket_type_name VARCHAR(100) NOT NULL,
    qr_token_hash VARCHAR(128) NOT NULL UNIQUE,
    status VARCHAR(32) NOT NULL,
    issued_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    cancelled_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS ticketing.outbox (
    id UUID PRIMARY KEY,
    topic VARCHAR(255) NOT NULL,
    message_key VARCHAR(255) NOT NULL,
    payload JSONB NOT NULL,
    headers JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    published_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_ticketing_outbox_unpublished
    ON ticketing.outbox (created_at ASC)
    WHERE published_at IS NULL;

CREATE TABLE IF NOT EXISTS ticketing.processed_message (
    message_id VARCHAR(255) PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Seed initial event ticket types for QA verification
INSERT INTO ticketing.ticket_type (id, event_id, name, price_cents, currency, quota_total, quantity_sold, version)
VALUES
    ('11111111-1111-1111-1111-111111111101', 'nyxos-opening-night', 'GENERAL', 2500, 'USD', 200, 0, 0),
    ('11111111-1111-1111-1111-111111111102', 'nyxos-opening-night', 'VIP', 7500, 'USD', 50, 0, 0)
ON CONFLICT (id) DO NOTHING;