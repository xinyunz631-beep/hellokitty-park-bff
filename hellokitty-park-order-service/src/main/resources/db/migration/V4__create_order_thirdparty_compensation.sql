CREATE TABLE IF NOT EXISTS park_order_thirdparty_compensation (
    id BIGSERIAL PRIMARY KEY,
    compensation_no VARCHAR(64) NOT NULL UNIQUE,
    order_no VARCHAR(64) NOT NULL,
    scene_type VARCHAR(32) NOT NULL,
    vendor VARCHAR(32) NOT NULL,
    operation VARCHAR(96) NOT NULL,
    business_no VARCHAR(128) NOT NULL,
    compensation_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    request_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    response_payload JSONB,
    error_message VARCHAR(512),
    retry_count INTEGER NOT NULL DEFAULT 0,
    next_retry_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_park_order_thirdparty_compensation_status
        CHECK (compensation_status IN ('PENDING', 'PROCESSING', 'SUCCESS', 'FAILED', 'SKIPPED'))
);

COMMENT ON TABLE park_order_thirdparty_compensation IS '订单三方补偿任务表，记录深大上报、退单等失败后待补偿事项';
COMMENT ON COLUMN park_order_thirdparty_compensation.compensation_no IS '补偿任务号';
COMMENT ON COLUMN park_order_thirdparty_compensation.vendor IS '三方系统：SHENDA/ZHIYOUBAO/PAY';
COMMENT ON COLUMN park_order_thirdparty_compensation.operation IS '补偿操作，例如 shenda.uploadBill、shenda.refundBill';
COMMENT ON COLUMN park_order_thirdparty_compensation.business_no IS '业务单号，订单号或退款号';

CREATE INDEX IF NOT EXISTS idx_park_order_thirdparty_compensation_order
    ON park_order_thirdparty_compensation (order_no, compensation_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_park_order_thirdparty_compensation_vendor
    ON park_order_thirdparty_compensation (vendor, operation, compensation_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_park_order_thirdparty_compensation_next_retry
    ON park_order_thirdparty_compensation (compensation_status, next_retry_at)
    WHERE compensation_status IN ('PENDING', 'FAILED');
