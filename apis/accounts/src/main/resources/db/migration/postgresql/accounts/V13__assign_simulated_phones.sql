CREATE SEQUENCE simubank.simulated_phone_seq
    START WITH 1
    MAXVALUE 99999999
    NO CYCLE;

ALTER TABLE simubank.bank_accounts
    ADD COLUMN simulated_phone VARCHAR(11) NOT NULL
    DEFAULT ('009' || lpad(nextval('simubank.simulated_phone_seq')::text, 8, '0')),
    ADD CONSTRAINT unique_simulated_phone UNIQUE (simulated_phone),
    ADD CONSTRAINT valid_simulated_phone CHECK (simulated_phone ~ '^009[0-9]{8}$');

ALTER SEQUENCE simubank.simulated_phone_seq
    OWNED BY simubank.bank_accounts.simulated_phone;
