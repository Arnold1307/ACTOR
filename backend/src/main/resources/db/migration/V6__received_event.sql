CREATE TABLE received_event (
    event_id UUID PRIMARY KEY,
    endpoint TEXT NOT NULL,
    status TEXT NOT NULL,
    reason TEXT,
    received_at TIMESTAMPTZ NOT NULL
);
