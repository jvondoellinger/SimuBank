CREATE TABLE simubank.scheduled_payments (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    method VARCHAR(24) NOT NULL,
    destination_account UUID REFERENCES simubank.bank_accounts(id) ON DELETE CASCADE,
    amount BIGINT NOT NULL CHECK(amount>0),
    description VARCHAR(140) NOT NULL,
    due_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    status VARCHAR(24) NOT NULL,
    payment_version BIGINT NOT NULL DEFAULT -1,
    failure_code VARCHAR(80),
    CHECK((method='INTERNAL_TRANSFER')=(destination_account IS NOT NULL))
);
CREATE INDEX scheduled_payments_due_idx ON simubank.scheduled_payments(due_at,id) WHERE status='SCHEDULED';
CREATE INDEX scheduled_payments_owner_idx ON simubank.scheduled_payments(user_id,created_at DESC);
