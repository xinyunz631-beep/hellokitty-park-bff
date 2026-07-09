CREATE TABLE IF NOT EXISTS promotion_coupon_exchange_code (
    id BIGSERIAL PRIMARY KEY,
    exchange_code VARCHAR(64) NOT NULL UNIQUE,
    template_no VARCHAR(64) NOT NULL,
    code_status VARCHAR(32) NOT NULL DEFAULT 'AVAILABLE',
    user_id VARCHAR(64),
    coupon_no VARCHAR(64),
    issued_at TIMESTAMPTZ,
    expired_at TIMESTAMPTZ,
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0
);

COMMENT ON TABLE promotion_coupon_exchange_code IS '优惠券兑换码表，由运营或 worker 写入，BFF 兑换时占用并发券';
COMMENT ON COLUMN promotion_coupon_exchange_code.exchange_code IS '兑换码，全局唯一';
COMMENT ON COLUMN promotion_coupon_exchange_code.template_no IS '兑换后发放的券模板编号';
COMMENT ON COLUMN promotion_coupon_exchange_code.code_status IS '兑换码状态：AVAILABLE 可兑换，USED 已兑换，DISABLED 停用，EXPIRED 已过期';
COMMENT ON COLUMN promotion_coupon_exchange_code.user_id IS '兑换用户 ID，由 BFF 登录态推导后写入';
COMMENT ON COLUMN promotion_coupon_exchange_code.coupon_no IS '兑换成功后生成的用户券实例编号';
COMMENT ON COLUMN promotion_coupon_exchange_code.issued_at IS '兑换发券时间';
COMMENT ON COLUMN promotion_coupon_exchange_code.expired_at IS '兑换码过期时间，空表示不过期';

CREATE INDEX IF NOT EXISTS idx_coupon_exchange_template_status
    ON promotion_coupon_exchange_code (template_no, code_status);
CREATE INDEX IF NOT EXISTS idx_coupon_exchange_user_status
    ON promotion_coupon_exchange_code (user_id, code_status);
