CREATE TABLE IF NOT EXISTS pay_payment_record (
    id BIGSERIAL PRIMARY KEY,
    pay_no VARCHAR(64) NOT NULL UNIQUE,
    order_no VARCHAR(64) NOT NULL,
    channel VARCHAR(32) NOT NULL,
    subject VARCHAR(128) NOT NULL,
    description VARCHAR(512),
    amount_cent BIGINT NOT NULL,
    currency VARCHAR(8) NOT NULL DEFAULT 'CNY',
    user_uuid VARCHAR(64),
    channel_open_id VARCHAR(128),
    payer_id VARCHAR(128),
    status VARCHAR(32) NOT NULL,
    channel_trade_no VARCHAR(128),
    channel_prepay_id VARCHAR(256),
    payment_params JSONB,
    request_payload JSONB,
    callback_payload JSONB,
    paid_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_pay_payment_record_amount_positive CHECK (amount_cent > 0)
);

CREATE INDEX IF NOT EXISTS idx_pay_payment_record_order_no
    ON pay_payment_record (order_no);

CREATE INDEX IF NOT EXISTS idx_pay_payment_record_user_uuid
    ON pay_payment_record (user_uuid);

CREATE INDEX IF NOT EXISTS idx_pay_payment_record_channel_open_id
    ON pay_payment_record (channel, channel_open_id);

CREATE INDEX IF NOT EXISTS idx_pay_payment_record_channel_trade_no
    ON pay_payment_record (channel, channel_trade_no);

CREATE INDEX IF NOT EXISTS idx_pay_payment_record_status
    ON pay_payment_record (status);
