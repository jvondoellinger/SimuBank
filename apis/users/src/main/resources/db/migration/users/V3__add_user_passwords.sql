ALTER TABLE users
    ADD COLUMN password_hash VARCHAR(512) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN password_updated_at DATETIME(6) NULL,
    ADD CONSTRAINT ck_users_password CHECK (
        (password_hash IS NULL AND password_updated_at IS NULL)
        OR (password_hash IS NOT NULL AND CHAR_LENGTH(TRIM(password_hash)) > 0
            AND password_updated_at IS NOT NULL AND password_updated_at >= created_at AND password_updated_at <= updated_at)
    );
