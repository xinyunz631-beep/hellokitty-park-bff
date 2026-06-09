CREATE TABLE IF NOT EXISTS pay_payment_refund_record (
    id BIGSERIAL PRIMARY KEY,
    pay_refund_no VARCHAR(64) NOT NULL UNIQUE,
    refund_no VARCHAR(64) NOT NULL UNIQUE,
    pay_no VARCHAR(64) NOT NULL,
    order_no VARCHAR(64) NOT NULL,
    channel VARCHAR(32) NOT NULL,
    amount_cent BIGINT NOT NULL,
    currency VARCHAR(8) NOT NULL DEFAULT 'CNY',
    refund_status VARCHAR(32) NOT NULL,
    reason VARCHAR(256),
    request_payload JSONB,
    response_payload JSONB,
    refunded_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_pay_payment_refund_amount_positive CHECK (amount_cent > 0)
);

CREATE INDEX IF NOT EXISTS idx_pay_payment_refund_pay_no
    ON pay_payment_refund_record (pay_no);

CREATE INDEX IF NOT EXISTS idx_pay_payment_refund_order_no
    ON pay_payment_refund_record (order_no);

CREATE INDEX IF NOT EXISTS idx_pay_payment_refund_status
    ON pay_payment_refund_record (refund_status);
