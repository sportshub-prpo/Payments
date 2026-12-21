--liquibase formatted sql

--changeset rok:001-create-payments
CREATE TABLE payments (
    id              UUID            PRIMARY KEY,
    reservation_id  UUID            NOT NULL,
    user_id         UUID            NOT NULL,
    amount          NUMERIC(12, 2)  NOT NULL CHECK (amount >= 0),
    currency        VARCHAR(3)         NOT NULL,
    status          VARCHAR(16)     NOT NULL,
    provider_tx_id  VARCHAR(128),
    idempotency_key UUID            NOT NULL UNIQUE,
    created_at      TIMESTAMPTZ     NOT NULL,
    version         BIGINT          NOT NULL DEFAULT 0
);

CREATE INDEX idx_payments_user_created ON payments (user_id, created_at, id);
CREATE INDEX idx_payments_status ON payments (status);

--rollback DROP TABLE IF EXISTS payments;