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

COMMENT ON TABLE park_order IS '订单主表，记录小程序门票、商城、餐饮订单的订单头信息';
COMMENT ON COLUMN park_order.id IS '主键 ID，自增';
COMMENT ON COLUMN park_order.order_no IS '订单号，全局唯一，BFF 生成并贯穿订单、促销、支付链路';
COMMENT ON COLUMN park_order.user_id IS '用户 ID，当前使用小程序 openId 或会员用户标识';
COMMENT ON COLUMN park_order.platform IS '登录平台：WECHAT/ALIPAY 等';
COMMENT ON COLUMN park_order.app_id IS '小程序或应用 appId';
COMMENT ON COLUMN park_order.external_user_id IS '第三方平台用户 ID，例如 openId/支付宝 userId';
COMMENT ON COLUMN park_order.scene_type IS '订单场景：TICKET/MALL/DINING';
COMMENT ON COLUMN park_order.order_status IS '订单状态：PENDING_PAYMENT 待支付、PAID 已支付、CANCELED 已取消、CLOSED 已关闭';
COMMENT ON COLUMN park_order.payment_channel IS '支付渠道：WECHAT/ALIPAY 等，默认 WECHAT';
COMMENT ON COLUMN park_order.channel IS '业务下单渠道：WECHAT/ALIPAY/H5/ADMIN 等，默认 WECHAT';
COMMENT ON COLUMN park_order.member_level IS '下单时会员等级快照';
COMMENT ON COLUMN park_order.original_amount_cent IS '商品原始总金额，单位分，等于订单明细金额合计';
COMMENT ON COLUMN park_order.freight_amount_cent IS '运费金额，单位分';
COMMENT ON COLUMN park_order.discount_amount_cent IS '商品优惠金额，单位分';
COMMENT ON COLUMN park_order.freight_discount_cent IS '运费优惠金额，单位分';
COMMENT ON COLUMN park_order.payable_amount_cent IS '应付金额，单位分，原始金额加运费减优惠后金额';
COMMENT ON COLUMN park_order.quote_snapshot_no IS '促销试算快照号，由 promotion-service quote 返回';
COMMENT ON COLUMN park_order.promotion_snapshot_no IS '促销锁定快照号，由 promotion-service lock 返回';
COMMENT ON COLUMN park_order.selected_coupon_nos IS '用户选择的优惠券编号列表，JSON 数组';
COMMENT ON COLUMN park_order.context_payload IS '下单上下文扩展信息，JSON 对象，例如游玩日期、门店、业务来源等';
COMMENT ON COLUMN park_order.contact_name IS '联系人姓名';
COMMENT ON COLUMN park_order.contact_phone IS '联系人手机号';
COMMENT ON COLUMN park_order.remark IS '用户订单备注';
COMMENT ON COLUMN park_order.created_at IS '创建时间';
COMMENT ON COLUMN park_order.updated_at IS '最后更新时间';
COMMENT ON COLUMN park_order.paid_at IS '支付成功时间';
COMMENT ON COLUMN park_order.canceled_at IS '取消时间';
COMMENT ON COLUMN park_order.deleted IS '逻辑删除标记';
COMMENT ON COLUMN park_order.version IS '乐观锁版本号';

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

COMMENT ON TABLE park_order_item IS '订单明细表，记录订单内票项、商品或餐饮 SKU 明细';
COMMENT ON COLUMN park_order_item.id IS '主键 ID，自增';
COMMENT ON COLUMN park_order_item.order_no IS '订单号，关联 park_order.order_no';
COMMENT ON COLUMN park_order_item.line_no IS '前端明细行号，同一订单内唯一';
COMMENT ON COLUMN park_order_item.item_id IS '商品、票项或菜品 ID';
COMMENT ON COLUMN park_order_item.item_type IS '明细类型：TICKET/SKU/DISH';
COMMENT ON COLUMN park_order_item.item_name IS '商品、票项或菜品名称快照';
COMMENT ON COLUMN park_order_item.category_id IS '类目 ID 快照';
COMMENT ON COLUMN park_order_item.brand_id IS '品牌 ID 快照';
COMMENT ON COLUMN park_order_item.unit_price_cent IS '单价，单位分';
COMMENT ON COLUMN park_order_item.quantity IS '购买数量';
COMMENT ON COLUMN park_order_item.amount_cent IS '明细金额，单位分，单价乘数量';
COMMENT ON COLUMN park_order_item.attributes IS '明细扩展属性，JSON 对象，例如游客类型、规格、口味等';
COMMENT ON COLUMN park_order_item.created_at IS '创建时间';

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
