CREATE TABLE simubank.client_changes (
    request_id UUID PRIMARY KEY,
    client_id UUID NOT NULL UNIQUE REFERENCES simubank.clients(id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    contact_version BIGINT NOT NULL,
    proposed JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0 CHECK(attempts >= 0)
);
CREATE TABLE simubank.client_change_limits (
    client_id UUID PRIMARY KEY REFERENCES simubank.clients(id) ON DELETE CASCADE,
    window_start TIMESTAMPTZ NOT NULL,
    requests INTEGER NOT NULL CHECK(requests > 0),
    last_request_at TIMESTAMPTZ NOT NULL
);
