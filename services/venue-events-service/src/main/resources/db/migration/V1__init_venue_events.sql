CREATE SCHEMA IF NOT EXISTS venue_events;

CREATE TABLE IF NOT EXISTS venue_events.venue (
  id UUID PRIMARY KEY,
  name VARCHAR(150) NOT NULL,
  address VARCHAR(250) NOT NULL,
  city VARCHAR(80) NOT NULL,
  max_capacity INT NOT NULL CHECK (max_capacity > 0),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS venue_events.event (
  id UUID PRIMARY KEY,
  venue_id UUID NOT NULL REFERENCES venue_events.venue(id),
  name VARCHAR(160) NOT NULL,
  description VARCHAR(500),
  starts_at TIMESTAMPTZ NOT NULL,
  capacity INT NOT NULL CHECK (capacity > 0),
  status VARCHAR(20) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS venue_events.outbox_event (
  id UUID PRIMARY KEY,
  topic VARCHAR(120) NOT NULL,
  aggregate_key VARCHAR(120) NOT NULL,
  payload TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  published_at TIMESTAMPTZ
);

INSERT INTO venue_events.venue (id, name, address, city, max_capacity)
VALUES ('22222222-2222-2222-2222-222222222201', 'NyxOS Main Club', 'Av. Amazonas y Naciones Unidas', 'Quito', 500)
ON CONFLICT (id) DO NOTHING;

INSERT INTO venue_events.event (id, venue_id, name, description, starts_at, capacity, status)
VALUES ('22222222-2222-2222-2222-222222222202', '22222222-2222-2222-2222-222222222201', 'NyxOS Opening Night', 'Grand opening event in Quito', '2026-12-31T22:00:00Z', 250, 'PUBLISHED')
ON CONFLICT (id) DO NOTHING;