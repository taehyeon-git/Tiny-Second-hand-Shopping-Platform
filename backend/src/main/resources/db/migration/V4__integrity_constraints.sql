-- Keep only the newest outstanding reset token per user. Older tokens are retained for audit,
-- but are marked used before the partial uniqueness rule is added.
WITH ranked_reset_tokens AS (
    SELECT id,
           row_number() OVER (PARTITION BY user_id ORDER BY created_at DESC, id DESC) AS position
    FROM password_reset_tokens
    WHERE used_at IS NULL
)
UPDATE password_reset_tokens token
SET used_at = CURRENT_TIMESTAMP,
    updated_at = CURRENT_TIMESTAMP
FROM ranked_reset_tokens ranked
WHERE token.id = ranked.id
  AND ranked.position > 1;

CREATE UNIQUE INDEX uk_password_reset_one_active_user
    ON password_reset_tokens (user_id)
    WHERE used_at IS NULL;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM payments
        WHERE status IN ('READY', 'IN_PROGRESS', 'PAID')
        GROUP BY transaction_id HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Cannot add active payment uniqueness: duplicate active payments exist';
    END IF;
    IF EXISTS (SELECT 1 FROM refunds GROUP BY payment_id HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'Cannot add refund uniqueness: duplicate full refunds exist';
    END IF;
    IF EXISTS (
        SELECT 1 FROM reports
        GROUP BY reporter_id, target_type, target_id HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Cannot tighten report uniqueness: duplicate reporter/target rows exist';
    END IF;
END $$;

ALTER TABLE payments DROP CONSTRAINT uk_payment_transaction_paid;
CREATE UNIQUE INDEX uk_payment_transaction_active
    ON payments (transaction_id)
    WHERE status IN ('READY', 'IN_PROGRESS', 'PAID');

ALTER TABLE refunds
    ADD CONSTRAINT uk_refund_payment UNIQUE (payment_id);

ALTER TABLE reports DROP CONSTRAINT uk_report_duplicate;
ALTER TABLE reports
    ADD CONSTRAINT uk_report_reporter_target UNIQUE (reporter_id, target_type, target_id);

CREATE UNIQUE INDEX uk_dispute_transaction_open
    ON disputes (transaction_id)
    WHERE status = 'OPEN';

ALTER TABLE transactions ADD CONSTRAINT ck_transaction_status
    CHECK (status IN (
        'REQUESTED', 'ACCEPTED', 'REJECTED', 'PAYMENT_PENDING', 'PAID',
        'PREPARING_SHIPMENT', 'SHIPPED', 'DIRECT_MEETING_PENDING', 'DELIVERED',
        'PURCHASE_CONFIRMED', 'COMPLETED', 'CANCEL_REQUESTED', 'CANCELLED',
        'REFUND_REQUESTED', 'REFUNDED', 'DISPUTED'
    ));
ALTER TABLE transaction_status_histories ADD CONSTRAINT ck_transaction_history_to_status
    CHECK (to_status IN (
        'REQUESTED', 'ACCEPTED', 'REJECTED', 'PAYMENT_PENDING', 'PAID',
        'PREPARING_SHIPMENT', 'SHIPPED', 'DIRECT_MEETING_PENDING', 'DELIVERED',
        'PURCHASE_CONFIRMED', 'COMPLETED', 'CANCEL_REQUESTED', 'CANCELLED',
        'REFUND_REQUESTED', 'REFUNDED', 'DISPUTED'
    ));
ALTER TABLE transaction_status_histories ADD CONSTRAINT ck_transaction_history_from_status
    CHECK (from_status IS NULL OR from_status IN (
        'REQUESTED', 'ACCEPTED', 'REJECTED', 'PAYMENT_PENDING', 'PAID',
        'PREPARING_SHIPMENT', 'SHIPPED', 'DIRECT_MEETING_PENDING', 'DELIVERED',
        'PURCHASE_CONFIRMED', 'COMPLETED', 'CANCEL_REQUESTED', 'CANCELLED',
        'REFUND_REQUESTED', 'REFUNDED', 'DISPUTED'
    ));
ALTER TABLE payments ADD CONSTRAINT ck_payment_status
    CHECK (status IN ('READY', 'IN_PROGRESS', 'PAID', 'FAILED', 'CANCELLED', 'PARTIALLY_REFUNDED', 'REFUNDED'));
ALTER TABLE refunds ADD CONSTRAINT ck_refund_status
    CHECK (status IN ('REQUESTED', 'COMPLETED', 'FAILED'));
ALTER TABLE reports ADD CONSTRAINT ck_report_status
    CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'));
ALTER TABLE reports ADD CONSTRAINT ck_report_target_type
    CHECK (target_type IN ('PRODUCT', 'USER', 'MESSAGE', 'PUBLIC_MESSAGE', 'REVIEW'));
ALTER TABLE disputes ADD CONSTRAINT ck_dispute_status
    CHECK (status IN ('OPEN', 'RESOLVED'));
ALTER TABLE deliveries ADD CONSTRAINT ck_delivery_status
    CHECK (status IN ('ADDRESS_REGISTERED', 'SHIPPED', 'DELIVERED'));
ALTER TABLE direct_trade_schedules ADD CONSTRAINT ck_direct_schedule_status
    CHECK (status IN ('PROPOSED', 'ACCEPTED'));
ALTER TABLE user_sanctions ADD CONSTRAINT ck_user_sanction_period
    CHECK (ends_at IS NULL OR ends_at > starts_at);
