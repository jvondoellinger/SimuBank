CREATE TABLE simubank.domain_event_outbox (
    event_id UUID PRIMARY KEY,
    event_type VARCHAR(120) NOT NULL,
    payload JSONB NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    available_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    lease_token UUID,
    lease_until TIMESTAMPTZ,
    delivered_at TIMESTAMPTZ,
    failed_at TIMESTAMPTZ,
    last_failure VARCHAR(160),
    CHECK ((lease_token IS NULL) = (lease_until IS NULL))
);
CREATE INDEX domain_event_pending_idx ON simubank.domain_event_outbox(available_at,occurred_at)
    WHERE delivered_at IS NULL AND failed_at IS NULL;
