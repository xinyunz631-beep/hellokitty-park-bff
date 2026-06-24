ALTER TABLE admin_mall_product
    ADD COLUMN IF NOT EXISTS business_scope VARCHAR(32) NOT NULL DEFAULT 'mall',
    ADD COLUMN IF NOT EXISTS linked_biz_id VARCHAR(128),
    ADD COLUMN IF NOT EXISTS linked_biz_title VARCHAR(256),
    ADD COLUMN IF NOT EXISTS linked_biz_rule_text VARCHAR(512),
    ADD COLUMN IF NOT EXISTS member_level_codes JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS points_price BIGINT,
    ADD COLUMN IF NOT EXISTS shelf_status VARCHAR(32) NOT NULL DEFAULT 'missing',
    ADD COLUMN IF NOT EXISTS health_flags JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS fulfillment_methods JSONB NOT NULL DEFAULT '["express"]'::jsonb;

ALTER TABLE admin_mall_product
    ALTER COLUMN main_image_url DROP NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
          FROM pg_constraint
         WHERE conname = 'ck_admin_mall_product_business_scope'
    ) THEN
        ALTER TABLE admin_mall_product
            ADD CONSTRAINT ck_admin_mall_product_business_scope
            CHECK (business_scope IN ('mall', 'ticket', 'hotel', 'member', 'marketing'));
    END IF;

    IF NOT EXISTS (
        SELECT 1
          FROM pg_constraint
         WHERE conname = 'ck_admin_mall_product_shelf_status'
    ) THEN
        ALTER TABLE admin_mall_product
            ADD CONSTRAINT ck_admin_mall_product_shelf_status
            CHECK (shelf_status IN ('configured', 'partial', 'missing'));
    END IF;
END $$;

UPDATE admin_mall_product
   SET business_scope = CASE
           WHEN product_type = 'gift' THEN 'marketing'
           ELSE COALESCE(NULLIF(business_scope, ''), 'mall')
       END,
       shelf_status = CASE
           WHEN publish_status = 'published' AND sale_status = 'onSale' THEN 'configured'
           WHEN publish_status IN ('pendingReview', 'published') THEN 'partial'
           ELSE 'missing'
       END,
       fulfillment_methods = CASE
           WHEN product_type = 'virtual' THEN '["none"]'::jsonb
           WHEN COALESCE(shipping_rule ->> 'shippingMode', 'express') = 'none' THEN '["none"]'::jsonb
           ELSE '["express"]'::jsonb
       END
 WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_mall_product_scope
    ON admin_mall_product (business_scope, product_type, updated_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_mall_product_shelf
    ON admin_mall_product (shelf_status, updated_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_mall_product_channels
    ON admin_mall_product USING GIN (channels)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_mall_product_health
    ON admin_mall_product USING GIN (health_flags)
    WHERE deleted = FALSE;

COMMENT ON COLUMN admin_mall_product.business_scope IS '管理后台商城商品业务归属：mall/ticket/hotel/member/marketing';
COMMENT ON COLUMN admin_mall_product.linked_biz_id IS '外部业务对象 ID，用于票务、酒店、会员或营销对象联动';
COMMENT ON COLUMN admin_mall_product.linked_biz_title IS '外部业务对象展示名称';
COMMENT ON COLUMN admin_mall_product.linked_biz_rule_text IS '外部业务对象联动规则展示文本';
COMMENT ON COLUMN admin_mall_product.member_level_codes IS '会员权益商品适用等级编码';
COMMENT ON COLUMN admin_mall_product.points_price IS '积分或 K 币兑换价格';
COMMENT ON COLUMN admin_mall_product.shelf_status IS '货架配置状态：configured/partial/missing';
COMMENT ON COLUMN admin_mall_product.health_flags IS '商品健康标记，如 missingImage/missingSku/missingStock/missingShelf/missingDeliveryConfig/ready';
COMMENT ON COLUMN admin_mall_product.fulfillment_methods IS '履约方式：express/selfPickup/parkPickup/hotelDelivery/none';

ALTER TABLE admin_mall_recommendation
    ADD COLUMN IF NOT EXISTS source_ref_type VARCHAR(32),
    ADD COLUMN IF NOT EXISTS source_ref_id VARCHAR(128),
    ADD COLUMN IF NOT EXISTS source_ref_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS source_ref_label VARCHAR(256);

UPDATE admin_mall_recommendation
   SET source_ref_type = COALESCE(NULLIF(source_ref_type, ''), source_type),
       source_ref_id = COALESCE(NULLIF(source_ref_id, ''), NULLIF(keyword, '')),
       source_ref_ids = CASE
           WHEN source_ref_ids IS NULL OR jsonb_typeof(source_ref_ids) <> 'array' THEN '[]'::jsonb
           ELSE source_ref_ids
       END,
       source_ref_label = COALESCE(NULLIF(source_ref_label, ''), NULLIF(keyword, ''))
 WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_mall_recommend_source_ref
    ON admin_mall_recommendation (source_ref_type, source_ref_id, updated_at DESC)
    WHERE deleted = FALSE;

COMMENT ON COLUMN admin_mall_recommendation.source_ref_type IS '推荐来源类型，结构化替代 keyword 承载来源';
COMMENT ON COLUMN admin_mall_recommendation.source_ref_id IS '推荐来源单对象 ID';
COMMENT ON COLUMN admin_mall_recommendation.source_ref_ids IS '推荐来源多对象 ID 列表';
COMMENT ON COLUMN admin_mall_recommendation.source_ref_label IS '推荐来源展示名称';

ALTER TABLE admin_mall_gift_rule
    ADD COLUMN IF NOT EXISTS coupon_template_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS issued_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS locked_count INTEGER NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_admin_mall_gift_coupon_templates
    ON admin_mall_gift_rule USING GIN (coupon_template_ids)
    WHERE deleted = FALSE;

COMMENT ON COLUMN admin_mall_gift_rule.coupon_template_ids IS '赠品规则关联优惠券模板';
COMMENT ON COLUMN admin_mall_gift_rule.issued_count IS '赠品规则已发放数量';
COMMENT ON COLUMN admin_mall_gift_rule.locked_count IS '赠品规则锁定中数量';

CREATE TABLE IF NOT EXISTS admin_order_remark (
    id BIGSERIAL PRIMARY KEY,
    remark_id VARCHAR(96) NOT NULL UNIQUE,
    order_no VARCHAR(64) NOT NULL,
    visibility VARCHAR(32) NOT NULL DEFAULT 'internal',
    tags JSONB NOT NULL DEFAULT '[]'::jsonb,
    remark VARCHAR(512) NOT NULL,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_order_remark_visibility CHECK (visibility IN ('internal', 'customer_service'))
);

COMMENT ON TABLE admin_order_remark IS '后台订单运营备注历史表';
COMMENT ON COLUMN admin_order_remark.remark_id IS '订单备注业务 ID';
COMMENT ON COLUMN admin_order_remark.order_no IS '订单号';
COMMENT ON COLUMN admin_order_remark.visibility IS '备注可见范围：internal/customer_service';
COMMENT ON COLUMN admin_order_remark.tags IS '订单备注标签';
COMMENT ON COLUMN admin_order_remark.remark IS '运营备注内容';

CREATE INDEX IF NOT EXISTS idx_admin_order_remark_order
    ON admin_order_remark (order_no, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_order_remark_tags
    ON admin_order_remark USING GIN (tags)
    WHERE deleted = FALSE;
