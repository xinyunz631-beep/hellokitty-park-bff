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
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_cms_resource_scene_page_slot UNIQUE (scene_type, page_code, slot_code),
    CONSTRAINT ck_admin_cms_resource_scene CHECK (scene_type IN ('TICKET', 'MALL', 'DINING')),
    CONSTRAINT ck_admin_cms_resource_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE admin_cms_resource_slot IS '后台 CMS 资源位配置表，管理购票页和其他页面的图片位';
COMMENT ON COLUMN admin_cms_resource_slot.slot_no IS '资源位编号，全局唯一';
COMMENT ON COLUMN admin_cms_resource_slot.scene_type IS '场景类型：TICKET 门票，MALL 商城，DINING 餐饮';
COMMENT ON COLUMN admin_cms_resource_slot.page_code IS '页面编码，例如 PURCHASE_HOME';
COMMENT ON COLUMN admin_cms_resource_slot.slot_code IS '资源位编码，例如 PURCHASE_BANNER_01';
COMMENT ON COLUMN admin_cms_resource_slot.slot_name IS '资源位名称';
COMMENT ON COLUMN admin_cms_resource_slot.image_url IS '图片地址';
COMMENT ON COLUMN admin_cms_resource_slot.mobile_image_url IS '移动端图片地址';
COMMENT ON COLUMN admin_cms_resource_slot.link_type IS '跳转类型：PAGE 页面，URL 外链，MINI_PROGRAM 小程序';
COMMENT ON COLUMN admin_cms_resource_slot.link_target IS '跳转目标';
COMMENT ON COLUMN admin_cms_resource_slot.sort_order IS '排序值，越大越靠前';
COMMENT ON COLUMN admin_cms_resource_slot.status IS '状态：ENABLED 启用，DISABLED 停用';
COMMENT ON COLUMN admin_cms_resource_slot.holiday_available IS '节假日是否可用';
COMMENT ON COLUMN admin_cms_resource_slot.start_at IS '上线时间';
COMMENT ON COLUMN admin_cms_resource_slot.end_at IS '下线时间';
COMMENT ON COLUMN admin_cms_resource_slot.description IS '说明';
COMMENT ON COLUMN admin_cms_resource_slot.created_by IS '创建人';
COMMENT ON COLUMN admin_cms_resource_slot.updated_by IS '最后更新人';
COMMENT ON COLUMN admin_cms_resource_slot.created_at IS '创建时间';
COMMENT ON COLUMN admin_cms_resource_slot.updated_at IS '更新时间';
COMMENT ON COLUMN admin_cms_resource_slot.deleted IS '逻辑删除标识';
COMMENT ON COLUMN admin_cms_resource_slot.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_admin_cms_resource_scene_page_status
    ON admin_cms_resource_slot (scene_type, page_code, status, sort_order DESC);
CREATE INDEX IF NOT EXISTS idx_admin_cms_resource_slot_code
    ON admin_cms_resource_slot (slot_code);

INSERT INTO admin_cms_resource_slot (
    slot_no, scene_type, page_code, slot_code, slot_name, image_url, mobile_image_url,
    link_type, link_target, sort_order, status, holiday_available, start_at, end_at,
    description, created_by
) VALUES
('CMS_PURCHASE_BANNER_01', 'TICKET', 'PURCHASE_HOME', 'PURCHASE_BANNER_01', '购票页首屏 Banner', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/ticket/index', 100, 'ENABLED', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '测试环境默认购票页 Banner', 'system'),
('CMS_PURCHASE_BANNER_02', 'TICKET', 'PURCHASE_HOME', 'PURCHASE_BANNER_02', '购票页推荐位', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/ticket/index', 90, 'ENABLED', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '测试环境默认购票页推荐位', 'system'),
('CMS_PURCHASE_BANNER_03', 'TICKET', 'PURCHASE_HOME', 'PURCHASE_BANNER_03', '购票页底部宣传位', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg', 'PAGE', '/pages/ticket/index', 80, 'DISABLED', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day', '演示一个后台禁用的资源位', 'system')
ON CONFLICT (scene_type, page_code, slot_code) DO NOTHING;
