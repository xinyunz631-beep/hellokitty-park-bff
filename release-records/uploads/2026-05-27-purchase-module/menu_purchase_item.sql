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
    version INTEGER NOT NULL DEFAULT 0
);

COMMENT ON TABLE menu_purchase_item IS '购票菜单列表，前端购票页使用的推荐票种/套餐入口';

INSERT INTO menu_purchase_item (
    menu_no, scene_type, menu_name, subtitle, image_url, link_type, link_target,
    price_cent, original_price_cent, badge_text, sort_order, status, holiday_available,
    start_at, end_at, description, created_by
) VALUES
('MENU_TICKET_ADULT_1DAY', 'TICKET', '单日成人票', '一票畅玩 HelloKitty 乐园', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/ticket/detail?menuNo=MENU_TICKET_ADULT_1DAY', 9800, 12800, '早鸟', 100, 'ENABLED', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '测试环境购票列表默认票种', 'system'),
('MENU_TICKET_CHILD_1DAY', 'TICKET', '单日儿童票', '适合 1.2m 以下儿童', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/ticket/detail?menuNo=MENU_TICKET_CHILD_1DAY', 6800, 9800, '热卖', 90, 'ENABLED', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '测试环境购票列表默认票种', 'system'),
('MENU_TICKET_FAMILY_2P1C', 'TICKET', '亲子套票', '2 大 1 小家庭更划算', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/ticket/detail?menuNo=MENU_TICKET_FAMILY_2P1C', 16800, 21800, '推荐', 80, 'ENABLED', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '测试环境购票列表默认票种', 'system');
