CREATE TABLE simubank.user_deletion_cancellations (
    user_id UUID PRIMARY KEY REFERENCES simubank.users(id) ON DELETE CASCADE,
    email VARCHAR(254) NOT NULL,
    user_version BIGINT NOT NULL CHECK (user_version >= 0),
    digest VARCHAR(64) NOT NULL,
    window_started_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    requests INTEGER NOT NULL CHECK (requests BETWEEN 1 AND 3),
    failed_attempts INTEGER NOT NULL CHECK (failed_attempts BETWEEN 0 AND 5),
    requested_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    consumed_at TIMESTAMP(6) WITH TIME ZONE NULL,
    version BIGINT NOT NULL,
    CONSTRAINT ck_deletion_cancellation_dates CHECK (requested_at >= window_started_at AND expires_at > requested_at)
);
