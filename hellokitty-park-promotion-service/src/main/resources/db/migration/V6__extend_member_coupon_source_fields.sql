ALTER TABLE promotion_member_coupon
    ADD COLUMN IF NOT EXISTS source VARCHAR(32),
    ADD COLUMN IF NOT EXISTS source_name VARCHAR(128),
    ADD COLUMN IF NOT EXISTS package_no VARCHAR(64),
    ADD COLUMN IF NOT EXISTS refund_return_status VARCHAR(32) NOT NULL DEFAULT 'none';

COMMENT ON COLUMN promotion_member_coupon.source IS '发券来源：claim/kcoin/package/task/manual/exchange/refundReturn';
COMMENT ON COLUMN promotion_member_coupon.source_name IS '发券来源名称，活动、券包、任务或兑换项目名称';
COMMENT ON COLUMN promotion_member_coupon.package_no IS '来源券包实例号';
COMMENT ON COLUMN promotion_member_coupon.refund_return_status IS '退款返还状态：none/pending/returned/rejected/voided';

CREATE INDEX IF NOT EXISTS idx_promotion_member_coupon_package_no
    ON promotion_member_coupon (package_no);
