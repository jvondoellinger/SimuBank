CREATE TABLE simubank.statement_entries (
    user_id UUID NOT NULL,
    reference_id UUID NOT NULL,
    category VARCHAR(24) NOT NULL,
    method VARCHAR(32) NOT NULL,
    actual_method VARCHAR(32),
    direction VARCHAR(24) NOT NULL,
    amount BIGINT NOT NULL CHECK(amount>0),
    refunded_amount BIGINT NOT NULL CHECK(refunded_amount>=0 AND refunded_amount<=amount),
    status VARCHAR(30) NOT NULL,
    description VARCHAR(140) NOT NULL,
    version BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY(user_id,reference_id,category)
);
CREATE INDEX statement_owner_idx ON simubank.statement_entries(user_id,created_at DESC,reference_id);
CREATE TABLE simubank.statement_status_history (
    user_id UUID NOT NULL,
    reference_id UUID NOT NULL,
    category VARCHAR(24) NOT NULL,
    version BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    refunded_amount BIGINT NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY(user_id,reference_id,category,version),
    FOREIGN KEY(user_id,reference_id,category) REFERENCES simubank.statement_entries(user_id,reference_id,category) ON DELETE CASCADE
);
