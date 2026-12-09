CREATE TABLE users (
    id BINARY(16) NOT NULL,
    email VARCHAR(254) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    deactivated_at DATETIME(6) NULL,
    deletion_requested_at DATETIME(6) NULL,
    deletion_scheduled_at DATETIME(6) NULL,
    status_before_blocking VARCHAR(32) NULL,
    status_before_deletion VARCHAR(32) NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_status CHECK (status IN ('PENDING', 'ACTIVE', 'BLOCKED', 'INACTIVE', 'DELETION_SCHEDULED')),
    CONSTRAINT ck_users_dates CHECK (updated_at >= created_at)
);

CREATE INDEX idx_users_status_deletion ON users (status, deletion_scheduled_at);
