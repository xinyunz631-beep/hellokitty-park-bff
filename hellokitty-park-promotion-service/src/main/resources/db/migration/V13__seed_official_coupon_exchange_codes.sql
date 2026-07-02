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
COMMENT ON COLUMN promotion_coupon_exchange_code.id IS '自增主键';
COMMENT ON COLUMN promotion_coupon_exchange_code.exchange_code IS '兑换码，全局唯一';
COMMENT ON COLUMN promotion_coupon_exchange_code.template_no IS '兑换后发放的券模板编号';
COMMENT ON COLUMN promotion_coupon_exchange_code.code_status IS '兑换码状态：AVAILABLE 可兑换，USED 已兑换，DISABLED 停用，EXPIRED 已过期';
COMMENT ON COLUMN promotion_coupon_exchange_code.user_id IS '兑换用户 ID，由 BFF 登录态推导后写入';
COMMENT ON COLUMN promotion_coupon_exchange_code.coupon_no IS '兑换成功后生成的用户券实例编号';
COMMENT ON COLUMN promotion_coupon_exchange_code.issued_at IS '兑换发券时间';
COMMENT ON COLUMN promotion_coupon_exchange_code.expired_at IS '兑换码过期时间，空表示不过期';
COMMENT ON COLUMN promotion_coupon_exchange_code.created_by IS '创建人账号';
COMMENT ON COLUMN promotion_coupon_exchange_code.updated_by IS '更新人账号';
COMMENT ON COLUMN promotion_coupon_exchange_code.created_at IS '创建时间';
COMMENT ON COLUMN promotion_coupon_exchange_code.updated_at IS '更新时间';
COMMENT ON COLUMN promotion_coupon_exchange_code.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_coupon_exchange_template_status
    ON promotion_coupon_exchange_code (template_no, code_status);

CREATE INDEX IF NOT EXISTS idx_coupon_exchange_user_status
    ON promotion_coupon_exchange_code (user_id, code_status);

WITH official_batches(template_no, code_prefix, code_count) AS (
    VALUES
        ('PARK_TICKET_ORDER_20260618131828', 'HKP-TICKET-EXP-202607', 30),
        ('coupon_a18abc80c789442b99725e4be8d67cb1', 'HKP-MALL5A-202607', 100),
        ('KCOIN_GIFT_VOUCHER_20260625', 'HKP-KCOIN-GIFT-202607', 100),
        ('coupon_e0fc79a6ceb94442947d6f0358f40e5d', 'HKP-MALL5B-202607', 100),
        ('coupon_08299be2b4494fb5a4d87353c378191e', 'HKP-DINING5A-202607', 100),
        ('coupon_b9694cf930ab403aa49bba61e7903abc', 'HKP-DINING5B-202607', 100),
        ('TPL_DINING_10', 'HKP-DINING10-202607', 100),
        ('1882234', 'HKP-NEWGIFT-202607', 100),
        ('TPL_TICKET_BIRTHDAY_50', 'HKP-BIRTHDAY50-202607', 100),
        ('TPL_MALL_PLATFORM_20', 'HKP-MALL20-202607', 100)
),
enabled_templates AS (
    SELECT b.template_no,
           b.code_prefix,
           b.code_count,
           LEAST(
               COALESCE(t.valid_end_at, TIMESTAMPTZ '2026-12-31 23:59:59+08'),
               TIMESTAMPTZ '2026-12-31 23:59:59+08'
           ) AS expired_at
      FROM official_batches b
      JOIN promotion_coupon_template t ON t.template_no = b.template_no
     WHERE t.deleted = FALSE
       AND t.status = 'ENABLED'
       AND b.template_no <> 'uat_TICKET_ORDER_MQICE8TS'
       AND (
           COALESCE(t.validity_type, 'FIXED') = 'AFTER_CLAIM'
           OR t.valid_end_at >= CURRENT_TIMESTAMP
       )
),
generated_codes AS (
    SELECT template_no,
           code_prefix || '-' || LPAD(series_no::text, 4, '0') AS exchange_code,
           expired_at
      FROM enabled_templates
     CROSS JOIN LATERAL generate_series(1, code_count) AS series_no
)
INSERT INTO promotion_coupon_exchange_code (
    exchange_code,
    template_no,
    code_status,
    expired_at,
    created_by,
    updated_by
)
SELECT exchange_code,
       template_no,
       'AVAILABLE',
       expired_at,
       'system',
       'system'
  FROM generated_codes
ON CONFLICT (exchange_code) DO NOTHING;
