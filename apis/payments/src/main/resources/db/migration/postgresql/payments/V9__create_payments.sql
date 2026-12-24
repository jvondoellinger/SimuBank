CREATE TABLE simubank.payments (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    method VARCHAR(24) NOT NULL,
    direction VARCHAR(16) NOT NULL,
    amount BIGINT NOT NULL CHECK(amount>0),
    description VARCHAR(140) NOT NULL,
    status VARCHAR(30) NOT NULL,
    expected_success BOOLEAN,
    actual_method VARCHAR(32),
    intent_id VARCHAR(120) UNIQUE,
    session_id VARCHAR(120) UNIQUE,
    action_url TEXT,
    refunded_amount BIGINT NOT NULL DEFAULT 0 CHECK(refunded_amount>=0 AND refunded_amount<=amount),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    retry_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    attempts INTEGER NOT NULL DEFAULT 0,
    lease_token UUID,
    lease_until TIMESTAMPTZ,
    CHECK((lease_token IS NULL)=(lease_until IS NULL))
);
CREATE INDEX payments_owner_idx ON simubank.payments(user_id,created_at DESC);
CREATE INDEX payments_pending_idx ON simubank.payments(retry_at) WHERE status IN ('PENDING','REFUND_PENDING');
CREATE TABLE simubank.card_roulette (
    user_id UUID PRIMARY KEY,
    next_success BOOLEAN
);
CREATE TABLE simubank.stripe_events (
    event_id VARCHAR(120) PRIMARY KEY,
    payment_id UUID NOT NULL REFERENCES simubank.payments(id) ON DELETE CASCADE,
    received_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
