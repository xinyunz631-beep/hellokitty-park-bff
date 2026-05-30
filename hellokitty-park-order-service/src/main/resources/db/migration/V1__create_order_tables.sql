CREATE TABLE IF NOT EXISTS park_order (
    id BIGSERIAL PRIMARY KEY,
    order_no VARCHAR(64) NOT NULL UNIQUE,
    user_id VARCHAR(128) NOT NULL,
    platform VARCHAR(32),
    app_id VARCHAR(64),
    external_user_id VARCHAR(128),
    scene_type VARCHAR(32) NOT NULL,
    order_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_PAYMENT',
    payment_channel VARCHAR(32) NOT NULL DEFAULT 'WECHAT',
    channel VARCHAR(32) NOT NULL DEFAULT 'WECHAT',
    member_level VARCHAR(32),
    original_amount_cent BIGINT NOT NULL DEFAULT 0,
    freight_amount_cent BIGINT NOT NULL DEFAULT 0,
    discount_amount_cent BIGINT NOT NULL DEFAULT 0,
    freight_discount_cent BIGINT NOT NULL DEFAULT 0,
    payable_amount_cent BIGINT NOT NULL DEFAULT 0,
    quote_snapshot_no VARCHAR(64),
    promotion_snapshot_no VARCHAR(64),
    selected_coupon_nos JSONB,
    context_payload JSONB,
    contact_name VARCHAR(64),
    contact_phone VARCHAR(32),
    remark VARCHAR(512),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paid_at TIMESTAMPTZ,
    canceled_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_park_order_status CHECK (order_status IN ('PENDING_PAYMENT', 'PAID', 'CANCELED', 'CLOSED')),
    CONSTRAINT ck_park_order_scene CHECK (scene_type IN ('TICKET', 'MALL', 'DINING')),
    CONSTRAINT ck_park_order_amount CHECK (
        original_amount_cent >= 0
        AND freight_amount_cent >= 0
        AND discount_amount_cent >= 0
        AND freight_discount_cent >= 0
        AND payable_amount_cent >= 0
    )
);

COMMENT ON TABLE park_order IS '订单主表，记录小程序门票、商城、餐饮订单';
COMMENT ON COLUMN park_order.order_no IS '订单号，全局唯一';
COMMENT ON COLUMN park_order.user_id IS '用户 ID，当前使用小程序 openId 或会员用户标识';
COMMENT ON COLUMN park_order.scene_type IS '订单场景：TICKET/MALL/DINING';
COMMENT ON COLUMN park_order.order_status IS '订单状态：PENDING_PAYMENT/PAID/CANCELED/CLOSED';
COMMENT ON COLUMN park_order.quote_snapshot_no IS '促销试算快照号';
COMMENT ON COLUMN park_order.promotion_snapshot_no IS '促销锁定快照号';

CREATE INDEX IF NOT EXISTS idx_park_order_user_scene_status
    ON park_order (user_id, scene_type, order_status, created_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_park_order_user_scene_created
    ON park_order (user_id, scene_type, created_at DESC, id DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_park_order_promotion_snapshot
    ON park_order (promotion_snapshot_no)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS park_order_item (
    id BIGSERIAL PRIMARY KEY,
    order_no VARCHAR(64) NOT NULL,
    line_no VARCHAR(64) NOT NULL,
    item_id VARCHAR(128) NOT NULL,
    item_type VARCHAR(32) NOT NULL,
    item_name VARCHAR(128) NOT NULL,
    category_id VARCHAR(128),
    brand_id VARCHAR(128),
    unit_price_cent BIGINT NOT NULL,
    quantity INTEGER NOT NULL,
    amount_cent BIGINT NOT NULL,
    attributes JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_park_order_item_line UNIQUE (order_no, line_no),
    CONSTRAINT fk_park_order_item_order_no FOREIGN KEY (order_no)
        REFERENCES park_order (order_no) ON DELETE CASCADE,
    CONSTRAINT ck_park_order_item_quantity CHECK (quantity > 0),
    CONSTRAINT ck_park_order_item_amount CHECK (unit_price_cent > 0 AND amount_cent > 0)
);

COMMENT ON TABLE park_order_item IS '订单明细表';
COMMENT ON COLUMN park_order_item.line_no IS '前端明细行号';
COMMENT ON COLUMN park_order_item.item_type IS '明细类型：TICKET/SKU/DISH';

CREATE INDEX IF NOT EXISTS idx_park_order_item_order_no
    ON park_order_item (order_no, id ASC);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
          FROM pg_constraint
         WHERE conname = 'fk_park_order_item_order_no'
    ) THEN
        ALTER TABLE park_order_item
            ADD CONSTRAINT fk_park_order_item_order_no
            FOREIGN KEY (order_no) REFERENCES park_order (order_no) ON DELETE CASCADE;
    END IF;
END $$;
