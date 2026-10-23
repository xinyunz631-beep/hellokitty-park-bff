CREATE TABLE IF NOT EXISTS thirdparty_wechat_subscribe_message_idempotency (
    idempotency_key VARCHAR(160) PRIMARY KEY,
    request_hash VARCHAR(64) NOT NULL,
    request_status VARCHAR(16) NOT NULL,
    response_payload JSONB,
    error_code VARCHAR(64),
    error_message VARCHAR(512),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_thirdparty_wechat_subscribe_message_status
        CHECK (request_status IN ('PROCESSING', 'SUCCESS', 'FAILED', 'UNKNOWN'))
);

CREATE INDEX IF NOT EXISTS idx_thirdparty_wechat_subscribe_message_status_created
    ON thirdparty_wechat_subscribe_message_idempotency (request_status, created_at);
