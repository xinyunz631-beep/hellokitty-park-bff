CREATE TABLE IF NOT EXISTS thirdparty_api_call_log (
    id BIGSERIAL PRIMARY KEY,
    trace_id VARCHAR(64),
    vendor VARCHAR(32) NOT NULL,
    operation VARCHAR(96) NOT NULL,
    endpoint VARCHAR(512) NOT NULL,
    http_method VARCHAR(16) NOT NULL,
    business_order_no VARCHAR(128),
    request_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    response_payload JSONB,
    response_body TEXT,
    call_status VARCHAR(16) NOT NULL,
    vendor_code VARCHAR(64),
    error_code VARCHAR(64),
    error_message VARCHAR(512),
    duration_ms BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_thirdparty_api_call_log_duration_non_negative
        CHECK (duration_ms >= 0),
    CONSTRAINT ck_thirdparty_api_call_log_status
        CHECK (call_status IN ('SUCCESS', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_thirdparty_api_call_log_trace_id
    ON thirdparty_api_call_log (trace_id);

CREATE INDEX IF NOT EXISTS idx_thirdparty_api_call_log_business_order_no
    ON thirdparty_api_call_log (business_order_no);

CREATE INDEX IF NOT EXISTS idx_thirdparty_api_call_log_vendor_operation_created
    ON thirdparty_api_call_log (vendor, operation, created_at);

CREATE INDEX IF NOT EXISTS idx_thirdparty_api_call_log_status_created
    ON thirdparty_api_call_log (call_status, created_at);

CREATE INDEX IF NOT EXISTS idx_thirdparty_api_call_log_vendor_code
    ON thirdparty_api_call_log (vendor_code);

CREATE INDEX IF NOT EXISTS idx_thirdparty_api_call_log_created_at
    ON thirdparty_api_call_log (created_at);
