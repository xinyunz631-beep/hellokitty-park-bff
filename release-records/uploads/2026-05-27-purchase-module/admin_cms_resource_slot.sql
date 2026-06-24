CREATE TABLE IF NOT EXISTS admin_cms_resource_slot (
    id BIGSERIAL PRIMARY KEY,
    slot_no VARCHAR(64) NOT NULL UNIQUE,
    scene_type VARCHAR(32) NOT NULL,
    page_code VARCHAR(64) NOT NULL,
    slot_code VARCHAR(64) NOT NULL,
    slot_name VARCHAR(128) NOT NULL,
    image_url VARCHAR(512) NOT NULL,
    mobile_image_url VARCHAR(512),
    link_type VARCHAR(32) NOT NULL DEFAULT 'PAGE',
    link_target VARCHAR(256) NOT NULL,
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

COMMENT ON TABLE admin_cms_resource_slot IS '后台 CMS 资源位配置表，管理购票页和其他页面的图片位';

INSERT INTO admin_cms_resource_slot (
    slot_no, scene_type, page_code, slot_code, slot_name, image_url, mobile_image_url,
    link_type, link_target, sort_order, status, holiday_available, start_at, end_at,
    description, created_by
) VALUES
('CMS_PURCHASE_BANNER_01', 'TICKET', 'PURCHASE_HOME', 'PURCHASE_BANNER_01', '购票页首屏 Banner', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/ticket/index', 100, 'ENABLED', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '测试环境默认购票页 Banner', 'system'),
('CMS_PURCHASE_BANNER_02', 'TICKET', 'PURCHASE_HOME', 'PURCHASE_BANNER_02', '购票页推荐位', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/ticket/index', 90, 'ENABLED', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '测试环境默认购票页推荐位', 'system'),
('CMS_PURCHASE_BANNER_03', 'TICKET', 'PURCHASE_HOME', 'PURCHASE_BANNER_03', '购票页底部宣传位', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/ticket/index', 80, 'DISABLED', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '演示一个后台禁用的资源位', 'system');
