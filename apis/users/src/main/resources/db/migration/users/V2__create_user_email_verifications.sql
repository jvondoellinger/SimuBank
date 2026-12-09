CREATE TABLE user_email_verifications (
    user_id BINARY(16) NOT NULL,
    email VARCHAR(254) NOT NULL,
    digest VARCHAR(64) NOT NULL,
    requested_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    failed_attempts INTEGER NOT NULL,
    consumed_at DATETIME(6) NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_user_email_verifications PRIMARY KEY (user_id),
    CONSTRAINT fk_verification_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_verification_attempts CHECK (failed_attempts BETWEEN 0 AND 5)
);
