ALTER TABLE park_order
    ADD COLUMN IF NOT EXISTS parent_order_no VARCHAR(64);

ALTER TABLE park_order
    ADD COLUMN IF NOT EXISTS order_type VARCHAR(32);

CREATE INDEX IF NOT EXISTS idx_park_order_parent_order_no
    ON park_order (parent_order_no)
    WHERE deleted = FALSE AND parent_order_no IS NOT NULL;

COMMENT ON COLUMN park_order.parent_order_no IS '套餐主订单号；子订单指向主单，主单为空';
COMMENT ON COLUMN park_order.order_type IS '订单类型：package=套餐主单；TICKET/DINING/PHOTO/FAST_PASS/MASCOT/THEATER/MALL_COUPON=套餐子单';

CREATE TABLE IF NOT EXISTS park_package_fulfillment (
    id BIGSERIAL PRIMARY KEY,
    parent_order_no VARCHAR(64) NOT NULL,
    child_order_no VARCHAR(64) NOT NULL,
    item_no VARCHAR(64) NOT NULL,
    item_type VARCHAR(32) NOT NULL,
    item_name VARCHAR(128) NOT NULL,
    quantity INTEGER NOT NULL,
    used_quantity INTEGER NOT NULL DEFAULT 0,
    fulfillment_type VARCHAR(32) NOT NULL,
    verify_source VARCHAR(32),
    status VARCHAR(32) NOT NULL DEFAULT 'UNUSED',
    coupon_no VARCHAR(64),
    payload JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_park_package_fulfillment UNIQUE (parent_order_no, item_no),
    CONSTRAINT ck_park_package_fulfillment_qty CHECK (quantity > 0 AND used_quantity >= 0 AND used_quantity <= quantity)
);

CREATE INDEX IF NOT EXISTS idx_park_package_fulfillment_child
    ON park_package_fulfillment (child_order_no);

COMMENT ON TABLE park_package_fulfillment IS '套餐子项履约进度，主订单关联多个子订单后按项核销';
