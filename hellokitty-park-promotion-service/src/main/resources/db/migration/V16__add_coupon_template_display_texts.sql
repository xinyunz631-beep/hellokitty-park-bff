-- 优惠券详情四项展示配置（使用门槛/适用范围/领取来源/使用说明富文本）
-- 契约：hkp-admin docs/codex/admin-api-requirements/coupon-detail-display-content-2026-09-07.md
ALTER TABLE promotion_coupon_template
    ADD COLUMN IF NOT EXISTS usage_threshold_text VARCHAR(500),
    ADD COLUMN IF NOT EXISTS applicable_scope_text VARCHAR(500),
    ADD COLUMN IF NOT EXISTS claim_source_text VARCHAR(500),
    ADD COLUMN IF NOT EXISTS usage_instruction_html TEXT;
