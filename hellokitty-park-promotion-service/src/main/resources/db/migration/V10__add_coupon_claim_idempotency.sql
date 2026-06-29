CREATE TABLE IF NOT EXISTS promotion_coupon_claim_operation (
    id BIGSERIAL PRIMARY KEY,
    user_id VARCHAR(128) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    template_no VARCHAR(128) NOT NULL,
    activity_id VARCHAR(128),
    request_hash VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'processing',
    coupon_no VARCHAR(128),
    response_payload JSONB,
    operated_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_promotion_coupon_claim_operation_key UNIQUE (user_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_promotion_coupon_claim_operation_activity
    ON promotion_coupon_claim_operation (activity_id, updated_at DESC)
    WHERE activity_id IS NOT NULL AND activity_id <> '';

CREATE INDEX IF NOT EXISTS idx_promotion_coupon_claim_operation_coupon
    ON promotion_coupon_claim_operation (coupon_no)
    WHERE coupon_no IS NOT NULL AND coupon_no <> '';
