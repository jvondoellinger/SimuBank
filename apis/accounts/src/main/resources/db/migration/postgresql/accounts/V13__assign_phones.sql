CREATE SEQUENCE simubank.phone_seq
    START WITH 1
    MAXVALUE 99999999
    NO CYCLE;

ALTER TABLE simubank.bank_accounts
    ADD COLUMN random_key UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    ADD COLUMN phone VARCHAR(11) NOT NULL
    DEFAULT ('009' || lpad(nextval('simubank.phone_seq')::text, 8, '0')),
    ADD CONSTRAINT unique_phone UNIQUE (phone),
    ADD CONSTRAINT valid_phone CHECK (phone ~ '^009[0-9]{8}$');

ALTER SEQUENCE simubank.phone_seq
    OWNED BY simubank.bank_accounts.phone;
