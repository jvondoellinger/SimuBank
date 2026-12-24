CREATE TABLE simubank.client_addresses (
    id UUID PRIMARY KEY,
    postal_code VARCHAR(8) NOT NULL,
    street VARCHAR(160) NOT NULL,
    house_number VARCHAR(30) NOT NULL,
    complement VARCHAR(100) NOT NULL,
    neighborhood VARCHAR(100) NOT NULL,
    city VARCHAR(100) NOT NULL,
    state VARCHAR(2) NOT NULL,
    verified_at TIMESTAMPTZ NOT NULL,
    UNIQUE(postal_code, street, house_number, complement, neighborhood, city, state)
);
CREATE TABLE simubank.clients (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL UNIQUE,
    cpf VARCHAR(11) NOT NULL UNIQUE,
    full_name VARCHAR(160) NOT NULL,
    birth_date DATE NOT NULL,
    address_id UUID NOT NULL REFERENCES simubank.client_addresses(id),
    version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX clients_address_idx ON simubank.clients(address_id);
