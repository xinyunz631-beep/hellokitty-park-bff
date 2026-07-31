CREATE TABLE IF NOT EXISTS admin_ai_config_draft (
    id BIGSERIAL PRIMARY KEY,
    draft_id VARCHAR(64) NOT NULL UNIQUE,
    instruction TEXT NOT NULL,
    summary TEXT NOT NULL DEFAULT '',
    items JSONB NOT NULL DEFAULT '[]'::jsonb,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    created_by VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    applied_by VARCHAR(128),
    applied_at TIMESTAMPTZ,
    apply_message TEXT,
    CONSTRAINT ck_admin_ai_config_draft_status CHECK (status IN ('DRAFT', 'APPLIED', 'FAILED'))
);

COMMENT ON TABLE admin_ai_config_draft IS 'AI 智能配置调价草稿表，记录指令原文、解析明细和人工确认人';
COMMENT ON COLUMN admin_ai_config_draft.instruction IS '管理员输入的自然语言调价指令原文';
COMMENT ON COLUMN admin_ai_config_draft.summary IS 'AI 对指令的中文解读，供人工复核';
COMMENT ON COLUMN admin_ai_config_draft.items IS '解析后的调价项 JSON（业务域、目标、现价、目标价、明细）';
COMMENT ON COLUMN admin_ai_config_draft.status IS '草稿状态：DRAFT 待确认、APPLIED 已应用、FAILED 应用存在失败项';
COMMENT ON COLUMN admin_ai_config_draft.apply_message IS '人工确认应用后的中文结果说明，含失败明细';

CREATE INDEX IF NOT EXISTS idx_admin_ai_config_draft_created_at
    ON admin_ai_config_draft (created_at DESC, id DESC);

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('AI_CONFIG', 'SYSTEM_CONFIG', 'MENU', 'AI 智能配置', '/system/ai-config', 'system/ai-config', NULL, NULL, 'robot', 33, TRUE, 'ENABLED', '自然语言调价草稿与人工确认页面', 'system', 'system'),
('AI_CONFIG_APPLY', 'AI_CONFIG', 'BUTTON', '应用调价草稿', NULL, NULL, NULL, NULL, NULL, 30, TRUE, 'ENABLED', '人工确认应用 AI 调价草稿按钮', 'system', 'system'),
('API_ADMIN_AI_CONFIG_READ', 'AI_CONFIG', 'API', 'AI 智能配置查询接口', NULL, NULL, 'GET', '/api/admin-config/ai/**', NULL, 20, FALSE, 'ENABLED', 'AI 调价草稿列表和详情查询接口', 'system', 'system'),
('API_ADMIN_AI_CONFIG', 'AI_CONFIG', 'API', 'AI 智能配置编辑接口', NULL, NULL, 'POST', '/api/admin-config/ai/**', NULL, 10, FALSE, 'ENABLED', 'AI 调价草稿创建和应用接口', 'system', 'system')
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
 WHERE permission_code IN (
    'AI_CONFIG',
    'AI_CONFIG_APPLY',
    'API_ADMIN_AI_CONFIG_READ',
    'API_ADMIN_AI_CONFIG'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
