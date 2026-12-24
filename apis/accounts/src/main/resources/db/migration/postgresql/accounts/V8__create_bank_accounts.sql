CREATE TABLE simubank.bank_accounts (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL UNIQUE,
    client_id UUID NOT NULL UNIQUE,
    balance BIGINT NOT NULL DEFAULT 0 CHECK(balance>=0),
    reserved BIGINT NOT NULL DEFAULT 0 CHECK(reserved>=0 AND reserved<=balance),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE simubank.account_entries (
    account_id UUID NOT NULL REFERENCES simubank.bank_accounts(id) ON DELETE CASCADE,
    reference_id UUID NOT NULL,
    operation VARCHAR(30) NOT NULL,
    amount BIGINT NOT NULL CHECK(amount>0),
    balance_delta BIGINT NOT NULL,
    reserved_delta BIGINT NOT NULL,
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY(account_id,reference_id,operation)
);
CREATE TABLE simubank.account_transfers (
    id UUID PRIMARY KEY,
    source_account UUID REFERENCES simubank.bank_accounts(id) ON DELETE SET NULL,
    destination_account UUID REFERENCES simubank.bank_accounts(id) ON DELETE SET NULL,
    amount BIGINT NOT NULL CHECK(amount>0),
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK(source_account IS NULL OR destination_account IS NULL OR source_account<>destination_account)
);
