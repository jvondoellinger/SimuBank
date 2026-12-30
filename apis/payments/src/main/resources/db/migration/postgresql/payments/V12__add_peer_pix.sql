ALTER TABLE simubank.payments
    ADD COLUMN peer_pix BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN sender_id UUID,
    ADD COLUMN pix_code TEXT,
    ADD COLUMN pix_image TEXT,
    ADD COLUMN pix_expires_at TIMESTAMPTZ,
    ADD CONSTRAINT peer_pix_deposit CHECK (
        NOT peer_pix OR (method = 'PIX' AND direction = 'DEPOSIT')
    ),
    ADD CONSTRAINT peer_pix_sender CHECK (
        sender_id IS NULL OR (peer_pix AND sender_id <> user_id)
    );

CREATE INDEX payments_pix_expiry_idx
    ON simubank.payments (pix_expires_at)
    WHERE peer_pix
        AND status IN ('REQUIRES_ACTION', 'PROCESSING');

CREATE INDEX payments_pix_sender_idx
    ON simubank.payments (sender_id)
    WHERE sender_id IS NOT NULL;
