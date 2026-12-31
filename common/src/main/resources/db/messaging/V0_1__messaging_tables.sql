-- Used by every service that sends or receives Kafka events. Version 0.x, so it runs before
-- the service's own migrations, which start at V1.

CREATE TABLE outbox_events (
    position     bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id     uuid        NOT NULL UNIQUE,
    topic        text        NOT NULL,
    event_key    text        NOT NULL,
    request_id   text        NOT NULL,
    event        text        NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    published_at timestamptz
);

-- Covers only the events still waiting, so it stays small as the table grows.
CREATE INDEX outbox_events_waiting ON outbox_events (position) WHERE published_at IS NULL;

CREATE TABLE processed_events (
    event_id     uuid        PRIMARY KEY,
    processed_at timestamptz NOT NULL DEFAULT now()
);
