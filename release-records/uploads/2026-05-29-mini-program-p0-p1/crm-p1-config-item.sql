CREATE TABLE IF NOT EXISTS crm_p1_config_item (
    id BIGSERIAL PRIMARY KEY,
    item_no VARCHAR(64) NOT NULL UNIQUE,
    item_type VARCHAR(32) NOT NULL,
    item_name VARCHAR(128) NOT NULL,
    subtitle VARCHAR(256),
    image_url VARCHAR(512),
    link_type VARCHAR(32) NOT NULL DEFAULT 'PAGE',
    link_target VARCHAR(512),
    price_cent BIGINT,
    original_price_cent BIGINT,
    points_cost INTEGER,
    stock_total INTEGER,
    stock_available INTEGER,
    badge_text VARCHAR(64),
    tag_text VARCHAR(128),
    sort_order INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    start_at TIMESTAMPTZ,
    end_at TIMESTAMPTZ,
    extra_payload TEXT,
    description VARCHAR(1024),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_crm_p1_item_type CHECK (item_type IN ('MALL', 'COUPON', 'EXCHANGE', 'HOTEL', 'SERVICE')),
    CONSTRAINT ck_crm_p1_item_status CHECK (status IN ('ENABLED', 'DISABLED')),
    CONSTRAINT ck_crm_p1_item_stock CHECK (
        stock_total IS NULL OR stock_available IS NULL OR stock_available <= stock_total
    )
);

COMMENT ON TABLE crm_p1_config_item IS 'CRM P1 功能配置表，承载小程序商城、领券、兑换、酒店和服务工具入口';
COMMENT ON COLUMN crm_p1_config_item.item_no IS '配置编号，全局唯一，例如 MALL_OFFICIAL';
COMMENT ON COLUMN crm_p1_config_item.item_type IS '配置类型：MALL 商城，COUPON 领券，EXCHANGE 兑换，HOTEL 酒店，SERVICE 服务入口';
COMMENT ON COLUMN crm_p1_config_item.item_name IS '配置名称';
COMMENT ON COLUMN crm_p1_config_item.subtitle IS '副标题或营销说明';
COMMENT ON COLUMN crm_p1_config_item.image_url IS '图片地址';
COMMENT ON COLUMN crm_p1_config_item.link_type IS '跳转类型：PAGE/URL/MINI_PROGRAM';
COMMENT ON COLUMN crm_p1_config_item.link_target IS '跳转目标';
COMMENT ON COLUMN crm_p1_config_item.price_cent IS '价格，单位分，酒店/商品类可用';
COMMENT ON COLUMN crm_p1_config_item.original_price_cent IS '原价，单位分';
COMMENT ON COLUMN crm_p1_config_item.points_cost IS '兑换所需成长值或 K 币';
COMMENT ON COLUMN crm_p1_config_item.stock_total IS '总库存';
COMMENT ON COLUMN crm_p1_config_item.stock_available IS '可用库存';
COMMENT ON COLUMN crm_p1_config_item.badge_text IS '角标文案';
COMMENT ON COLUMN crm_p1_config_item.tag_text IS '标签文案';
COMMENT ON COLUMN crm_p1_config_item.extra_payload IS '扩展 JSON 字符串，前端可按 item_type 解析';

CREATE INDEX IF NOT EXISTS idx_crm_p1_config_item_type_status
    ON crm_p1_config_item (item_type, status, sort_order DESC, id DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_crm_p1_config_item_no
    ON crm_p1_config_item (item_no)
    WHERE deleted = FALSE;

INSERT INTO crm_p1_config_item (
    item_no, item_type, item_name, subtitle, image_url, link_type, link_target,
    price_cent, original_price_cent, points_cost, stock_total, stock_available,
    badge_text, tag_text, sort_order, status, start_at, end_at, extra_payload,
    description, created_by
) VALUES
('MALL_OFFICIAL', 'MALL', '官方商城', 'Hello Kitty Park 官方商城', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/mall/index', NULL, NULL, NULL, NULL, NULL, '推荐', 'onlineStore', 100, 'ENABLED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '{"scene":"onlineStore"}', '会员资料页 onlineStore 入口', 'system'),
('COUPON_NEW_USER', 'COUPON', '新人礼券包', '注册会员可领取测试券包', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/coupon/index', 0, 0, NULL, 9999, 9999, '可领取', '新人专享', 100, 'ENABLED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '{"couponType":"PACKAGE","buttonText":"立即领取"}', '领券中心默认测试券包', 'system'),
('COUPON_MEMBER_DISCOUNT', 'COUPON', '会员购物折扣券', '商城/园区消费可用', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/coupon/detail?couponNo=COUPON_MEMBER_DISCOUNT', 0, 0, NULL, 9999, 9999, '9.8折', '会员权益', 90, 'ENABLED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '{"couponType":"PERCENT","discountPercent":98}', '会员领券中心折扣券', 'system'),
('EXCHANGE_KCOIN_GIFT', 'EXCHANGE', 'K 币礼品兑换', '6000 成长值可兑换测试礼品', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/exchange/detail?itemNo=EXCHANGE_KCOIN_GIFT', 0, 0, 6000, 100, 100, '可兑换', '成长值兑换', 100, 'ENABLED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '{"exchangeType":"GIFT","buttonText":"立即兑换"}', '兑换专区默认礼品', 'system'),
('EXCHANGE_SERVICE_VOUCHER', 'EXCHANGE', '服务兑换券', '可兑换园区服务测试券', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/exchange/detail?itemNo=EXCHANGE_SERVICE_VOUCHER', 0, 0, 3000, 100, 100, '服务券', '服务兑换', 90, 'ENABLED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '{"exchangeType":"SERVICE_VOUCHER","buttonText":"立即兑换"}', '服务兑换券默认配置', 'system'),
('HOTEL_HELLOKITTY_ROOM', 'HOTEL', 'Hello Kitty Park 酒店', '园区主题房测试入口', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/hotel/index', 39900, 59900, NULL, 20, 20, '限时', '主题酒店', 100, 'ENABLED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '{"priceUnit":"night","buttonText":"查看房型"}', '酒店服务默认配置', 'system'),
('SERVICE_MEMBER_BENEFIT', 'SERVICE', '会员权益', '查看等级权益', '', 'PAGE', '/pages/member/benefits', NULL, NULL, NULL, NULL, NULL, '', '会员', 100, 'ENABLED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '{}', '服务工具-会员权益', 'system'),
('SERVICE_ADDRESS', 'SERVICE', '我的地址', '管理收货地址', '', 'PAGE', '/pages/member/address', NULL, NULL, NULL, NULL, NULL, '', '地址', 90, 'ENABLED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '{}', '服务工具-我的地址', 'system'),
('SERVICE_LEGACY_BIND', 'SERVICE', '老会员绑定', '绑定旧会员身份', '', 'PAGE', '/pages/member/legacy-bind', NULL, NULL, NULL, NULL, NULL, '', '会员', 80, 'ENABLED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '{}', '服务工具-老会员绑定', 'system'),
('SERVICE_INVOICE', 'SERVICE', '开发票', '申请电子发票', '', 'PAGE', '/pages/service/invoice', NULL, NULL, NULL, NULL, NULL, '', '服务', 70, 'ENABLED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '{}', '服务工具-开发票', 'system'),
('SERVICE_CUSTOMER', 'SERVICE', '联系客服', '在线客服入口', '', 'PAGE', '/pages/service/customer', NULL, NULL, NULL, NULL, NULL, '', '服务', 60, 'ENABLED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '{}', '服务工具-联系客服', 'system')
ON CONFLICT (item_no) DO NOTHING;
