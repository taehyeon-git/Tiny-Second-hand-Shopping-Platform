ALTER TABLE payments
    ALTER COLUMN provider_payment_id TYPE VARCHAR(200),
    ADD COLUMN provider_order_id VARCHAR(64),
    ADD COLUMN currency VARCHAR(3) NOT NULL DEFAULT 'KRW',
    ADD COLUMN expires_at TIMESTAMPTZ;

CREATE UNIQUE INDEX uk_payments_provider_order_id
    ON payments (provider_order_id)
    WHERE provider_order_id IS NOT NULL;

CREATE UNIQUE INDEX uk_payments_provider_payment_id
    ON payments (provider, provider_payment_id)
    WHERE provider_payment_id IS NOT NULL;

ALTER TABLE payments
    ADD CONSTRAINT ck_payment_currency CHECK (currency = 'KRW'),
    ADD CONSTRAINT ck_payment_provider_order_id CHECK (
        provider_order_id IS NULL
        OR provider_order_id ~ '^[A-Za-z0-9_-]{6,64}$'
    );
