ALTER TABLE promotion_coupon_template
    ADD COLUMN IF NOT EXISTS validity_type VARCHAR(32) NOT NULL DEFAULT 'FIXED';

ALTER TABLE promotion_coupon_template
    ADD COLUMN IF NOT EXISTS valid_days_after_claim INTEGER;

COMMENT ON COLUMN promotion_coupon_template.validity_type IS '券有效期类型：FIXED 固定时间窗，AFTER_CLAIM 领取后按天生效';
COMMENT ON COLUMN promotion_coupon_template.valid_days_after_claim IS '领取后有效天数，仅 validity_type=AFTER_CLAIM 时生效';

UPDATE promotion_coupon_template
SET validity_type = 'FIXED'
WHERE validity_type IS NULL;

ALTER TABLE promotion_coupon_template
    ADD CONSTRAINT ck_coupon_template_valid_days_after_claim
        CHECK (valid_days_after_claim IS NULL OR valid_days_after_claim > 0);
