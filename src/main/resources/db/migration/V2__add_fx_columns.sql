ALTER TABLE transactions
    ADD COLUMN to_amount   BIGINT  NOT NULL DEFAULT 0,
    ADD COLUMN to_currency VARCHAR(3) NOT NULL DEFAULT 'USD';

-- Backfill: same-currency transfers have identical to_amount / to_currency
UPDATE transactions SET to_amount = amount, to_currency = currency;

ALTER TABLE transactions
    ALTER COLUMN to_amount   DROP DEFAULT,
    ALTER COLUMN to_currency DROP DEFAULT;
