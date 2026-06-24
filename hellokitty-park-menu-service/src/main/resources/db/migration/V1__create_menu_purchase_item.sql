CREATE TABLE IF NOT EXISTS menu_purchase_item (
    id BIGSERIAL PRIMARY KEY,
    menu_no VARCHAR(64) NOT NULL UNIQUE,
    scene_type VARCHAR(32) NOT NULL DEFAULT 'TICKET',
    menu_name VARCHAR(128) NOT NULL,
    subtitle VARCHAR(256),
    image_url VARCHAR(512),
    link_type VARCHAR(32) NOT NULL DEFAULT 'PAGE',
    link_target VARCHAR(256) NOT NULL,
    price_cent BIGINT NOT NULL DEFAULT 0,
    original_price_cent BIGINT,
    badge_text VARCHAR(64),
    sort_order INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    holiday_available BOOLEAN NOT NULL DEFAULT TRUE,
    start_at TIMESTAMPTZ,
    end_at TIMESTAMPTZ,
    description VARCHAR(512),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_menu_purchase_scene CHECK (scene_type IN ('TICKET', 'MALL', 'DINING')),
    CONSTRAINT ck_menu_purchase_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE menu_purchase_item IS '购票菜单列表，前端购票页使用的推荐票种/套餐入口';
COMMENT ON COLUMN menu_purchase_item.menu_no IS '菜单编号，全局唯一';
COMMENT ON COLUMN menu_purchase_item.scene_type IS '场景类型：TICKET 门票，MALL 商城，DINING 餐饮';
COMMENT ON COLUMN menu_purchase_item.menu_name IS '菜单名称';
COMMENT ON COLUMN menu_purchase_item.subtitle IS '副标题';
COMMENT ON COLUMN menu_purchase_item.image_url IS '展示图片地址';
COMMENT ON COLUMN menu_purchase_item.link_type IS '跳转类型：PAGE 页面，URL 外链，MINI_PROGRAM 小程序';
COMMENT ON COLUMN menu_purchase_item.link_target IS '跳转目标';
COMMENT ON COLUMN menu_purchase_item.price_cent IS '售价，单位分';
COMMENT ON COLUMN menu_purchase_item.original_price_cent IS '原价，单位分';
COMMENT ON COLUMN menu_purchase_item.badge_text IS '角标文案';
COMMENT ON COLUMN menu_purchase_item.sort_order IS '排序值，越大越靠前';
COMMENT ON COLUMN menu_purchase_item.status IS '状态：ENABLED 启用，DISABLED 停用';
COMMENT ON COLUMN menu_purchase_item.holiday_available IS '节假日是否可用';
COMMENT ON COLUMN menu_purchase_item.start_at IS '上线时间';
COMMENT ON COLUMN menu_purchase_item.end_at IS '下线时间';
COMMENT ON COLUMN menu_purchase_item.description IS '说明';
COMMENT ON COLUMN menu_purchase_item.created_by IS '创建人';
COMMENT ON COLUMN menu_purchase_item.updated_by IS '最后更新人';
COMMENT ON COLUMN menu_purchase_item.created_at IS '创建时间';
COMMENT ON COLUMN menu_purchase_item.updated_at IS '更新时间';
COMMENT ON COLUMN menu_purchase_item.deleted IS '逻辑删除标识';
COMMENT ON COLUMN menu_purchase_item.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_menu_purchase_scene_status
    ON menu_purchase_item (scene_type, status, sort_order DESC);
CREATE INDEX IF NOT EXISTS idx_menu_purchase_menu_no
    ON menu_purchase_item (menu_no);

INSERT INTO menu_purchase_item (
    menu_no, scene_type, menu_name, subtitle, image_url, link_type, link_target,
    price_cent, original_price_cent, badge_text, sort_order, status, holiday_available,
    start_at, end_at, description, created_by
) VALUES
('MENU_TICKET_ADULT_1DAY', 'TICKET', '单日成人票', '一票畅玩 HelloKitty 乐园', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/ticket/detail?menuNo=MENU_TICKET_ADULT_1DAY', 9800, 12800, '早鸟', 100, 'ENABLED', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '测试环境购票列表默认票种', 'system'),
('MENU_TICKET_CHILD_1DAY', 'TICKET', '单日儿童票', '适合 1.2m 以下儿童', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/ticket/detail?menuNo=MENU_TICKET_CHILD_1DAY', 6800, 9800, '热卖', 90, 'ENABLED', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '测试环境购票列表默认票种', 'system'),
('MENU_TICKET_FAMILY_2P1C', 'TICKET', '亲子套票', '2 大 1 小家庭更划算', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/ticket/detail?menuNo=MENU_TICKET_FAMILY_2P1C', 16800, 21800, '推荐', 80, 'ENABLED', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '测试环境购票列表默认票种', 'system')
ON CONFLICT (menu_no) DO NOTHING;
