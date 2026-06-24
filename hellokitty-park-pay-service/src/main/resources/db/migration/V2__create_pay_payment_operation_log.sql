CREATE TABLE IF NOT EXISTS pay_payment_operation_log (
    id BIGSERIAL PRIMARY KEY,
    pay_no VARCHAR(64),
    order_no VARCHAR(64),
    channel VARCHAR(32) NOT NULL,
    operation_type VARCHAR(32) NOT NULL,
    operation_status VARCHAR(32) NOT NULL,
    payment_status VARCHAR(32),
    channel_trade_no VARCHAR(128),
    amount_cent BIGINT,
    request_payload JSONB,
    response_payload JSONB,
    error_code VARCHAR(64),
    error_message VARCHAR(512),
    duration_ms BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_pay_payment_operation_log_amount_non_negative
        CHECK (amount_cent IS NULL OR amount_cent >= 0),
    CONSTRAINT ck_pay_payment_operation_log_duration_non_negative
        CHECK (duration_ms >= 0)
);

CREATE INDEX IF NOT EXISTS idx_pay_payment_operation_log_pay_no
    ON pay_payment_operation_log (pay_no);

CREATE INDEX IF NOT EXISTS idx_pay_payment_operation_log_order_no
    ON pay_payment_operation_log (order_no);

CREATE INDEX IF NOT EXISTS idx_pay_payment_operation_log_channel_type_created
    ON pay_payment_operation_log (channel, operation_type, created_at);

CREATE INDEX IF NOT EXISTS idx_pay_payment_operation_log_status
    ON pay_payment_operation_log (operation_status);

CREATE INDEX IF NOT EXISTS idx_pay_payment_operation_log_created_at
    ON pay_payment_operation_log (created_at);
