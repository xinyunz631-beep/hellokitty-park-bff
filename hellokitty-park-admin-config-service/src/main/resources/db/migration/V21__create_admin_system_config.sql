CREATE TABLE IF NOT EXISTS admin_system_config (
    id BIGSERIAL PRIMARY KEY,
    config_id VARCHAR(96) NOT NULL UNIQUE,
    config_code VARCHAR(128) NOT NULL UNIQUE,
    title VARCHAR(160) NOT NULL,
    kind VARCHAR(32) NOT NULL,
    biz_domain VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'pending',
    owner_team VARCHAR(128) NOT NULL,
    owner_name VARCHAR(128) NOT NULL,
    summary TEXT NOT NULL DEFAULT '',
    sort_order INTEGER,
    publish_status VARCHAR(32) NOT NULL DEFAULT 'draft',
    channels JSONB NOT NULL DEFAULT '["admin"]'::jsonb,
    effective_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expired_at TIMESTAMPTZ,
    operator_name VARCHAR(128),
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_by VARCHAR(128),
    updated_by VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_system_config_kind CHECK (kind IN (
        'devices', 'dictionaries', 'assets', 'notifications', 'exports', 'integrations',
        'messageTemplates', 'messageChannels', 'messageRecords', 'eventTopics', 'eventScenes', 'events', 'tasks'
    )),
    CONSTRAINT ck_admin_system_config_status CHECK (status IN ('active', 'pending', 'disabled', 'warning')),
    CONSTRAINT ck_admin_system_config_publish CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived'))
);

COMMENT ON TABLE admin_system_config IS '后台系统治理通用配置表';
COMMENT ON COLUMN admin_system_config.payload IS '前端 SystemConfigRecord 完整字段快照';

CREATE INDEX IF NOT EXISTS idx_admin_system_config_kind_status
    ON admin_system_config (kind, status, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_system_config_payload
    ON admin_system_config USING GIN (payload)
    WHERE deleted = FALSE;

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by
) VALUES
('SYSTEM_CONFIG', 'ACCESS', 'MENU', '系统设置', '/admin/system/settings', 'admin/system/settings/index', NULL, NULL, 'settings', 35, TRUE, 'ENABLED', '设备、字典、素材、通知、导出、集成、消息、事件和任务配置', 'system'),
('SYSTEM_CONFIG_EDIT', 'SYSTEM_CONFIG', 'BUTTON', '系统设置编辑', NULL, NULL, NULL, NULL, NULL, 50, TRUE, 'ENABLED', '新增和编辑系统设置配置', 'system'),
('API_ADMIN_SYSTEM_CONFIG_READ', 'SYSTEM_CONFIG', 'API', '系统设置查询接口', NULL, NULL, 'GET', '/api/admin-config/system/configs/**', NULL, 60, FALSE, 'ENABLED', '系统设置列表查询接口', 'system'),
('API_ADMIN_SYSTEM_CONFIG_CREATE', 'SYSTEM_CONFIG', 'API', '系统设置新增接口', NULL, NULL, 'POST', '/api/admin-config/system/configs/**', NULL, 50, FALSE, 'ENABLED', '系统设置新增接口', 'system'),
('API_ADMIN_SYSTEM_CONFIG_UPDATE', 'SYSTEM_CONFIG', 'API', '系统设置编辑接口', NULL, NULL, 'PUT', '/api/admin-config/system/configs/**', NULL, 40, FALSE, 'ENABLED', '系统设置编辑接口', 'system')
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
    updated_by = 'system',
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_access_permission.version + 1;

INSERT INTO admin_access_role_permission (role_code, permission_code)
SELECT 'SUPER_ADMIN', permission_code
  FROM admin_access_permission
 WHERE permission_code IN (
    'SYSTEM_CONFIG',
    'SYSTEM_CONFIG_EDIT',
    'API_ADMIN_SYSTEM_CONFIG_READ',
    'API_ADMIN_SYSTEM_CONFIG_CREATE',
    'API_ADMIN_SYSTEM_CONFIG_UPDATE'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
