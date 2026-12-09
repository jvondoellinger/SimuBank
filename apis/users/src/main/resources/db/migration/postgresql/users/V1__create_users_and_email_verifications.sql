CREATE TABLE simubank.users (
    id UUID NOT NULL,
    email VARCHAR(254) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    deactivated_at TIMESTAMP(6) WITH TIME ZONE NULL,
    deletion_requested_at TIMESTAMP(6) WITH TIME ZONE NULL,
    deletion_scheduled_at TIMESTAMP(6) WITH TIME ZONE NULL,
    status_before_blocking VARCHAR(32) NULL,
    status_before_deletion VARCHAR(32) NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_status CHECK (status IN ('PENDING', 'ACTIVE', 'BLOCKED', 'INACTIVE', 'DELETION_SCHEDULED')),
    CONSTRAINT ck_users_dates CHECK (updated_at >= created_at)
);

CREATE INDEX idx_users_status_deletion ON simubank.users (status, deletion_scheduled_at, id);
CREATE INDEX idx_users_created_id ON simubank.users (created_at, id);
CREATE INDEX idx_users_status_created_id ON simubank.users (status, created_at, id);

CREATE TABLE simubank.user_email_verifications (
    user_id UUID NOT NULL,
    email VARCHAR(254) NOT NULL,
    digest VARCHAR(64) NOT NULL,
    requested_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    failed_attempts INTEGER NOT NULL,
    consumed_at TIMESTAMP(6) WITH TIME ZONE NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_user_email_verifications PRIMARY KEY (user_id),
    CONSTRAINT fk_verification_user FOREIGN KEY (user_id) REFERENCES simubank.users(id) ON DELETE CASCADE,
    CONSTRAINT ck_verification_attempts CHECK (failed_attempts BETWEEN 0 AND 5)
);

ALTER TABLE simubank.users
    ADD COLUMN password_hash VARCHAR(512) NULL,
    ADD COLUMN password_updated_at TIMESTAMP(6) WITH TIME ZONE NULL,
    ADD CONSTRAINT ck_users_password CHECK (
        (password_hash IS NULL AND password_updated_at IS NULL)
        OR (password_hash IS NOT NULL AND CHAR_LENGTH(TRIM(password_hash)) > 0
            AND password_updated_at IS NOT NULL AND password_updated_at >= created_at AND password_updated_at <= updated_at)
    );
