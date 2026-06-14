CREATE TABLE users
(
    id         UUID PRIMARY KEY     DEFAULT gen_random_uuid(),
    first_name TEXT        NOT NULL,
    last_name  TEXT        NOT NULL,
    email      TEXT        NOT NULL UNIQUE,
    password   TEXT        NOT NULL,
    role       TEXT        NOT NULL DEFAULT 'CUSTOMER',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE accounts
(
    id         UUID PRIMARY KEY     DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users (id),
    currency   VARCHAR(3)     NOT NULL,
    balance    BIGINT      NOT NULL DEFAULT 0, -- cents!
    status     TEXT        NOT NULL DEFAULT 'ACTIVE',
    version    BIGINT      NOT NULL DEFAULT 0, -- optimistic lock
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT balance_non_negative CHECK (balance >= 0)
);

CREATE TABLE transactions
(
    id              UUID PRIMARY KEY     DEFAULT gen_random_uuid(),
    idempotency_key TEXT        NOT NULL UNIQUE,
    from_account_id UUID REFERENCES accounts (id),
    to_account_id   UUID REFERENCES accounts (id),
    amount          BIGINT      NOT NULL,
    currency        VARCHAR(3)     NOT NULL,
    type            TEXT        NOT NULL,
    status          TEXT        NOT NULL DEFAULT 'PENDING',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_transactions_from ON transactions (from_account_id);
CREATE INDEX idx_transactions_to ON transactions (to_account_id);
CREATE INDEX idx_accounts_user ON accounts (user_id);