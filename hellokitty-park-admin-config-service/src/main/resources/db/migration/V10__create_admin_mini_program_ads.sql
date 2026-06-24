CREATE TABLE IF NOT EXISTS admin_mini_program_ad_page (
    id BIGSERIAL PRIMARY KEY,
    page_no VARCHAR(64) NOT NULL UNIQUE,
    page_code VARCHAR(64) NOT NULL UNIQUE,
    page_name VARCHAR(128) NOT NULL,
    field_config JSONB NOT NULL DEFAULT '{"enabledFields":[],"imageRules":""}'::jsonb,
    sort_order INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    description VARCHAR(512),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_mini_program_ad_page_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE admin_mini_program_ad_page IS '后台小程序广告页面配置表';
COMMENT ON COLUMN admin_mini_program_ad_page.page_no IS '页面编号，全局唯一';
COMMENT ON COLUMN admin_mini_program_ad_page.page_code IS '页面编码，例如 index';
COMMENT ON COLUMN admin_mini_program_ad_page.page_name IS '页面名称';
COMMENT ON COLUMN admin_mini_program_ad_page.field_config IS '字段配置 JSON，包含 enabledFields 和 imageRules';
COMMENT ON COLUMN admin_mini_program_ad_page.sort_order IS '排序值，越大越靠前';
COMMENT ON COLUMN admin_mini_program_ad_page.status IS '状态：ENABLED 启用，DISABLED 停用';
COMMENT ON COLUMN admin_mini_program_ad_page.deleted IS '逻辑删除标识';

CREATE INDEX IF NOT EXISTS idx_admin_mini_program_ad_page_status_sort
    ON admin_mini_program_ad_page (status, sort_order DESC, id DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_mini_program_ad_slot (
    id BIGSERIAL PRIMARY KEY,
    slot_no VARCHAR(64) NOT NULL UNIQUE,
    page_code VARCHAR(64) NOT NULL,
    slot_code VARCHAR(64) NOT NULL,
    slot_name VARCHAR(128) NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    description VARCHAR(512),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_mini_program_ad_slot_page_slot UNIQUE (page_code, slot_code),
    CONSTRAINT ck_admin_mini_program_ad_slot_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE admin_mini_program_ad_slot IS '后台小程序广告资源位配置表';
COMMENT ON COLUMN admin_mini_program_ad_slot.slot_no IS '资源位编号，全局唯一';
COMMENT ON COLUMN admin_mini_program_ad_slot.page_code IS '页面编码';
COMMENT ON COLUMN admin_mini_program_ad_slot.slot_code IS '资源位编码，例如 index_banner';
COMMENT ON COLUMN admin_mini_program_ad_slot.slot_name IS '资源位名称';
COMMENT ON COLUMN admin_mini_program_ad_slot.status IS '状态：ENABLED 启用，DISABLED 停用';

CREATE INDEX IF NOT EXISTS idx_admin_mini_program_ad_slot_page_status_sort
    ON admin_mini_program_ad_slot (page_code, status, sort_order DESC, id DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_mini_program_ad_slot_code
    ON admin_mini_program_ad_slot (slot_code)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_mini_program_ad (
    id BIGSERIAL PRIMARY KEY,
    ad_no VARCHAR(96) NOT NULL UNIQUE,
    page_code VARCHAR(64) NOT NULL,
    slot_code VARCHAR(64) NOT NULL,
    title VARCHAR(128) NOT NULL,
    subtitle VARCHAR(256),
    content TEXT,
    rich_text TEXT,
    image_url VARCHAR(512),
    mobile_image_url VARCHAR(512),
    jump_type VARCHAR(32) NOT NULL DEFAULT 'currentMiniProgram',
    jump_target VARCHAR(512),
    jump_mini_program_app_id VARCHAR(128),
    sort_order INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    effective_at TIMESTAMPTZ,
    expired_at TIMESTAMPTZ,
    description VARCHAR(512),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_mini_program_ad_status CHECK (status IN ('ENABLED', 'DISABLED')),
    CONSTRAINT ck_admin_mini_program_ad_jump_type CHECK (jump_type IN ('currentMiniProgram', 'otherMiniProgram', 'h5', 'custom'))
);

COMMENT ON TABLE admin_mini_program_ad IS '后台小程序广告内容表';
COMMENT ON COLUMN admin_mini_program_ad.ad_no IS '广告编号，全局唯一';
COMMENT ON COLUMN admin_mini_program_ad.page_code IS '页面编码';
COMMENT ON COLUMN admin_mini_program_ad.slot_code IS '资源位编码';
COMMENT ON COLUMN admin_mini_program_ad.title IS '广告标题';
COMMENT ON COLUMN admin_mini_program_ad.rich_text IS '富文本内容';
COMMENT ON COLUMN admin_mini_program_ad.jump_type IS '跳转类型：currentMiniProgram、otherMiniProgram、h5、custom';
COMMENT ON COLUMN admin_mini_program_ad.effective_at IS '生效开始时间';
COMMENT ON COLUMN admin_mini_program_ad.expired_at IS '生效结束时间';

CREATE INDEX IF NOT EXISTS idx_admin_mini_program_ad_page_slot_status_sort
    ON admin_mini_program_ad (page_code, slot_code, status, sort_order DESC, id DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_mini_program_ad_visible_window
    ON admin_mini_program_ad (status, effective_at, expired_at)
    WHERE deleted = FALSE;

INSERT INTO admin_mini_program_ad_page (
    page_no, page_code, page_name, field_config, sort_order, status, description, created_by, updated_by
) VALUES (
    'MP_PAGE_index',
    'index',
    '首页',
    '{"enabledFields":["title","subtitle","content","imageUrl","jumpTarget"],"imageRules":"首页 Banner 建议 750x320，支持 JPEG、PNG、WebP"}'::jsonb,
    100,
    'ENABLED',
    '小程序首页默认广告页面',
    'system',
    'system'
)
ON CONFLICT (page_code) DO UPDATE SET
    page_name = EXCLUDED.page_name,
    field_config = EXCLUDED.field_config,
    sort_order = EXCLUDED.sort_order,
    status = EXCLUDED.status,
    description = EXCLUDED.description,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_mini_program_ad_page.version + 1;

INSERT INTO admin_mini_program_ad_slot (
    slot_no, page_code, slot_code, slot_name, sort_order, status, description, created_by, updated_by
) VALUES
('MP_SLOT_index_banner', 'index', 'index_banner', '首页顶部 Banner', 100, 'ENABLED', '首页首屏轮播/横幅广告位', 'system', 'system'),
('MP_SLOT_index_popup', 'index', 'index_popup', '首页弹窗广告', 90, 'ENABLED', '首页弹窗广告位', 'system', 'system')
ON CONFLICT (page_code, slot_code) DO UPDATE SET
    slot_name = EXCLUDED.slot_name,
    sort_order = EXCLUDED.sort_order,
    status = EXCLUDED.status,
    description = EXCLUDED.description,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_mini_program_ad_slot.version + 1;

INSERT INTO admin_mini_program_ad (
    ad_no, page_code, slot_code, title, subtitle, content, rich_text,
    image_url, mobile_image_url, jump_type, jump_target, jump_mini_program_app_id,
    sort_order, status, effective_at, expired_at, description, created_by, updated_by
) VALUES (
    'MP_AD_index_banner_default',
    'index',
    'index_banner',
    '欢迎来到 Hello Kitty 乐园',
    '小程序首页默认 Banner',
    '点击查看园区服务',
    NULL,
    'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg',
    'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg',
    'currentMiniProgram',
    '/pages/index/index',
    NULL,
    100,
    'ENABLED',
    CURRENT_TIMESTAMP - INTERVAL '1 day',
    CURRENT_TIMESTAMP + INTERVAL '180 days',
    '测试环境默认首页广告',
    'system',
    'system'
)
ON CONFLICT (ad_no) DO UPDATE SET
    page_code = EXCLUDED.page_code,
    slot_code = EXCLUDED.slot_code,
    title = EXCLUDED.title,
    subtitle = EXCLUDED.subtitle,
    content = EXCLUDED.content,
    rich_text = EXCLUDED.rich_text,
    image_url = EXCLUDED.image_url,
    mobile_image_url = EXCLUDED.mobile_image_url,
    jump_type = EXCLUDED.jump_type,
    jump_target = EXCLUDED.jump_target,
    jump_mini_program_app_id = EXCLUDED.jump_mini_program_app_id,
    sort_order = EXCLUDED.sort_order,
    status = EXCLUDED.status,
    effective_at = EXCLUDED.effective_at,
    expired_at = EXCLUDED.expired_at,
    description = EXCLUDED.description,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_mini_program_ad.version + 1;

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('CONTENT_MINI_PROGRAM_AD', 'CONTENT', 'MENU', '小程序广告', '/admin/content/mini-program-ads', 'admin/content/mini-program-ads/index', NULL, NULL, 'badge-ad', 250, TRUE, 'ENABLED', '小程序页面广告配置页面', 'system', 'system'),
('CONTENT_MINI_PROGRAM_AD_CREATE', 'CONTENT_MINI_PROGRAM_AD', 'BUTTON', '新增广告', NULL, NULL, NULL, NULL, NULL, 250, TRUE, 'ENABLED', '小程序广告新增按钮', 'system', 'system'),
('CONTENT_MINI_PROGRAM_AD_EDIT', 'CONTENT_MINI_PROGRAM_AD', 'BUTTON', '编辑广告', NULL, NULL, NULL, NULL, NULL, 240, TRUE, 'ENABLED', '小程序广告编辑按钮', 'system', 'system'),
('CONTENT_MINI_PROGRAM_AD_STATUS', 'CONTENT_MINI_PROGRAM_AD', 'BUTTON', '启停广告', NULL, NULL, NULL, NULL, NULL, 230, TRUE, 'ENABLED', '小程序广告启停按钮', 'system', 'system'),
('CONTENT_MINI_PROGRAM_AD_SORT', 'CONTENT_MINI_PROGRAM_AD', 'BUTTON', '广告排序', NULL, NULL, NULL, NULL, NULL, 220, TRUE, 'ENABLED', '小程序广告排序按钮', 'system', 'system'),
('API_ADMIN_MINI_PROGRAM_AD_READ', 'CONTENT_MINI_PROGRAM_AD', 'API', '小程序广告查询接口', NULL, NULL, 'GET', '/api/content/mini-program/**', NULL, 210, FALSE, 'ENABLED', '小程序广告页面、资源位和广告查询接口', 'system', 'system'),
('API_ADMIN_MINI_PROGRAM_AD_CREATE', 'CONTENT_MINI_PROGRAM_AD', 'API', '小程序广告新增接口', NULL, NULL, 'POST', '/api/content/mini-program/**', NULL, 200, FALSE, 'ENABLED', '小程序广告页面、资源位、广告新增和排序接口', 'system', 'system'),
('API_ADMIN_MINI_PROGRAM_AD_UPDATE', 'CONTENT_MINI_PROGRAM_AD', 'API', '小程序广告编辑接口', NULL, NULL, 'PUT', '/api/content/mini-program/**', NULL, 190, FALSE, 'ENABLED', '小程序广告页面、资源位和广告编辑接口', 'system', 'system'),
('API_ADMIN_MINI_PROGRAM_AD_STATUS', 'CONTENT_MINI_PROGRAM_AD', 'API', '小程序广告启停接口', NULL, NULL, 'PATCH', '/api/content/mini-program/**', NULL, 180, FALSE, 'ENABLED', '小程序广告页面、资源位和广告启停接口', 'system', 'system')
ON CONFLICT (permission_code) DO UPDATE SET
    parent_code = EXCLUDED.parent_code,
    permission_type = EXCLUDED.permission_type,
    permission_name = EXCLUDED.permission_name,
    route_path = EXCLUDED.route_path,
    component = EXCLUDED.component,
    api_method = EXCLUDED.api_method,
    api_path = EXCLUDED.api_path,
    icon = EXCLUDED.icon,
    sort_order = EXCLUDED.sort_order,
    visible = EXCLUDED.visible,
    status = EXCLUDED.status,
    description = EXCLUDED.description,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_access_permission.version + 1;

INSERT INTO admin_access_role_permission (role_code, permission_code)
SELECT 'SUPER_ADMIN', permission_code
  FROM admin_access_permission
 WHERE status = 'ENABLED'
   AND deleted = FALSE
ON CONFLICT (role_code, permission_code) DO NOTHING;
