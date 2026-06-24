CREATE TABLE IF NOT EXISTS promotion_refund_return_operation (
    id BIGSERIAL PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    order_no VARCHAR(64) NOT NULL,
    refund_no VARCHAR(64),
    request_coupon_nos TEXT NOT NULL DEFAULT '[]',
    status VARCHAR(32) NOT NULL DEFAULT 'processing',
    returned_count INTEGER NOT NULL DEFAULT 0,
    returned_coupon_nos TEXT NOT NULL DEFAULT '[]',
    operated_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_promotion_refund_return_idempotency UNIQUE (user_id, idempotency_key)
);

COMMENT ON TABLE promotion_refund_return_operation IS '优惠券退款返还幂等操作记录';
COMMENT ON COLUMN promotion_refund_return_operation.user_id IS '用户 ID 或会员 UUID';
COMMENT ON COLUMN promotion_refund_return_operation.idempotency_key IS '前端或业务侧传入的幂等键，同一用户内唯一';
COMMENT ON COLUMN promotion_refund_return_operation.order_no IS '退款对应订单号';
COMMENT ON COLUMN promotion_refund_return_operation.refund_no IS '退款单号';
COMMENT ON COLUMN promotion_refund_return_operation.request_coupon_nos IS '请求限定返还的券号 JSON 数组';
COMMENT ON COLUMN promotion_refund_return_operation.status IS '操作状态：processing/completed';
COMMENT ON COLUMN promotion_refund_return_operation.returned_count IS '首次操作实际返还数量';
COMMENT ON COLUMN promotion_refund_return_operation.returned_coupon_nos IS '首次操作实际返还券号 JSON 数组';
COMMENT ON COLUMN promotion_refund_return_operation.operated_at IS '首次操作完成时间';

CREATE INDEX IF NOT EXISTS idx_promotion_refund_return_order
    ON promotion_refund_return_operation (order_no);
