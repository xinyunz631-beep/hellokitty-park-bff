ALTER TABLE park_order
    ADD COLUMN IF NOT EXISTS pay_no VARCHAR(64),
    ADD COLUMN IF NOT EXISTS fulfillment_status VARCHAR(32) NOT NULL DEFAULT 'NOT_STARTED',
    ADD COLUMN IF NOT EXISTS refund_status VARCHAR(32) NOT NULL DEFAULT 'NONE';

ALTER TABLE park_order
    DROP CONSTRAINT IF EXISTS ck_park_order_status;
ALTER TABLE park_order
    ADD CONSTRAINT ck_park_order_status CHECK (
        order_status IN (
            'PENDING_PAYMENT',
            'PAYING',
            'PAID',
            'FULFILLING',
            'WAIT_USE',
            'FULFILLED',
            'PART_USED',
            'USED',
            'COMPLETED',
            'CANCELED',
            'CLOSED',
            'REFUND_REQUESTED',
            'REFUNDING',
            'PART_REFUNDED',
            'REFUNDED',
            'AFTER_SALE'
        )
    );

ALTER TABLE park_order
    DROP CONSTRAINT IF EXISTS ck_park_order_scene;
ALTER TABLE park_order
    ADD CONSTRAINT ck_park_order_scene CHECK (scene_type IN ('TICKET', 'MALL', 'DINING', 'HOTEL'));

ALTER TABLE park_order
    DROP CONSTRAINT IF EXISTS ck_park_order_fulfillment_status;
ALTER TABLE park_order
    ADD CONSTRAINT ck_park_order_fulfillment_status CHECK (
        fulfillment_status IN ('NOT_STARTED', 'PROCESSING', 'WAIT_USE', 'FULFILLED', 'FAILED', 'CANCELED')
    );

ALTER TABLE park_order
    DROP CONSTRAINT IF EXISTS ck_park_order_refund_status;
ALTER TABLE park_order
    ADD CONSTRAINT ck_park_order_refund_status CHECK (
        refund_status IN ('NONE', 'REQUESTED', 'PROCESSING', 'PART_REFUNDED', 'REFUNDED', 'REJECTED')
    );

CREATE INDEX IF NOT EXISTS idx_park_order_pay_no
    ON park_order (pay_no)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS park_order_status_event (
    id BIGSERIAL PRIMARY KEY,
    order_no VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32),
    operator_type VARCHAR(32) NOT NULL DEFAULT 'SYSTEM',
    operator_id VARCHAR(128),
    event_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_park_order_status_event_order
        FOREIGN KEY (order_no) REFERENCES park_order (order_no) ON DELETE CASCADE
);

COMMENT ON TABLE park_order_status_event IS '订单状态事件表，记录支付、履约、取消、退款和售后状态变化';
CREATE INDEX IF NOT EXISTS idx_park_order_status_event_order_created
    ON park_order_status_event (order_no, created_at DESC);

CREATE TABLE IF NOT EXISTS park_order_inventory_lock (
    id BIGSERIAL PRIMARY KEY,
    lock_no VARCHAR(64) NOT NULL UNIQUE,
    order_no VARCHAR(64) NOT NULL,
    line_no VARCHAR(64) NOT NULL,
    scene_type VARCHAR(32) NOT NULL,
    item_id VARCHAR(128) NOT NULL,
    sku_id VARCHAR(128),
    inventory_key VARCHAR(320) NOT NULL,
    inventory_date DATE,
    quantity INTEGER NOT NULL,
    lock_status VARCHAR(32) NOT NULL DEFAULT 'LOCKED',
    locked_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    confirmed_at TIMESTAMPTZ,
    released_at TIMESTAMPTZ,
    release_reason VARCHAR(256),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT fk_park_order_inventory_lock_order
        FOREIGN KEY (order_no) REFERENCES park_order (order_no) ON DELETE CASCADE,
    CONSTRAINT ck_park_order_inventory_lock_quantity CHECK (quantity > 0),
    CONSTRAINT ck_park_order_inventory_lock_scene CHECK (scene_type IN ('TICKET', 'MALL', 'DINING', 'HOTEL')),
    CONSTRAINT ck_park_order_inventory_lock_status CHECK (lock_status IN ('LOCKED', 'CONFIRMED', 'RELEASED', 'REFUNDED'))
);

COMMENT ON TABLE park_order_inventory_lock IS '订单库存锁表，按票务、商城 SKU、酒店房晚记录锁定和释放';
CREATE INDEX IF NOT EXISTS idx_park_order_inventory_lock_order
    ON park_order_inventory_lock (order_no, lock_status);
CREATE INDEX IF NOT EXISTS idx_park_order_inventory_lock_key_status
    ON park_order_inventory_lock (inventory_key, lock_status);

CREATE TABLE IF NOT EXISTS park_order_fulfillment (
    id BIGSERIAL PRIMARY KEY,
    fulfillment_no VARCHAR(64) NOT NULL UNIQUE,
    order_no VARCHAR(64) NOT NULL,
    line_no VARCHAR(64),
    scene_type VARCHAR(32) NOT NULL,
    fulfillment_type VARCHAR(32) NOT NULL,
    fulfillment_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    vendor VARCHAR(32),
    vendor_order_no VARCHAR(128),
    voucher_code VARCHAR(256),
    voucher_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    error_message VARCHAR(512),
    fulfilled_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT fk_park_order_fulfillment_order
        FOREIGN KEY (order_no) REFERENCES park_order (order_no) ON DELETE CASCADE,
    CONSTRAINT ck_park_order_fulfillment_scene CHECK (scene_type IN ('TICKET', 'MALL', 'DINING', 'HOTEL')),
    CONSTRAINT ck_park_order_fulfillment_status CHECK (fulfillment_status IN ('PENDING', 'PROCESSING', 'SUCCESS', 'FAILED', 'CANCELED', 'REFUNDED'))
);

COMMENT ON TABLE park_order_fulfillment IS '订单履约表，记录智游宝票务发码、酒店内部确认、商城发货或自提状态';
CREATE INDEX IF NOT EXISTS idx_park_order_fulfillment_order
    ON park_order_fulfillment (order_no, fulfillment_status);
CREATE INDEX IF NOT EXISTS idx_park_order_fulfillment_vendor_order
    ON park_order_fulfillment (vendor, vendor_order_no);

CREATE TABLE IF NOT EXISTS park_order_refund (
    id BIGSERIAL PRIMARY KEY,
    refund_no VARCHAR(64) NOT NULL UNIQUE,
    order_no VARCHAR(64) NOT NULL,
    pay_no VARCHAR(64),
    scene_type VARCHAR(32) NOT NULL,
    refund_amount_cent BIGINT NOT NULL,
    refund_status VARCHAR(32) NOT NULL DEFAULT 'REQUESTED',
    reason VARCHAR(512),
    line_nos JSONB NOT NULL DEFAULT '[]'::jsonb,
    thirdparty_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    pay_refund_no VARCHAR(64),
    error_message VARCHAR(512),
    requested_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT fk_park_order_refund_order
        FOREIGN KEY (order_no) REFERENCES park_order (order_no) ON DELETE CASCADE,
    CONSTRAINT ck_park_order_refund_scene CHECK (scene_type IN ('TICKET', 'MALL', 'DINING', 'HOTEL')),
    CONSTRAINT ck_park_order_refund_amount CHECK (refund_amount_cent >= 0),
    CONSTRAINT ck_park_order_refund_status CHECK (refund_status IN ('REQUESTED', 'PROCESSING', 'SUCCESS', 'FAILED', 'REJECTED'))
);

COMMENT ON TABLE park_order_refund IS '订单退款和售后单表，记录退款申请、三方退票、支付退款和售后状态';
CREATE INDEX IF NOT EXISTS idx_park_order_refund_order_status
    ON park_order_refund (order_no, refund_status, created_at DESC);
