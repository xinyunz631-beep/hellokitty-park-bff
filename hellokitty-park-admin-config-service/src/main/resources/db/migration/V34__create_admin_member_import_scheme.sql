CREATE TABLE IF NOT EXISTS admin_member_import_task (
    id BIGSERIAL PRIMARY KEY,
    task_id VARCHAR(96) NOT NULL,
    file_name VARCHAR(256) NOT NULL,
    file_url VARCHAR(1024),
    status VARCHAR(32) NOT NULL DEFAULT 'uploaded',
    total_count INTEGER NOT NULL DEFAULT 0,
    success_count INTEGER NOT NULL DEFAULT 0,
    fail_count INTEGER NOT NULL DEFAULT 0,
    error_file_url VARCHAR(1024),
    columns_snapshot JSONB NOT NULL DEFAULT '[]'::jsonb,
    error_rows_snapshot JSONB NOT NULL DEFAULT '[]'::jsonb,
    submit_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    submitted_at TIMESTAMPTZ,
    finished_at TIMESTAMPTZ,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_member_import_task_id UNIQUE (task_id),
    CONSTRAINT ck_admin_member_import_status CHECK (status IN ('uploaded', 'queued', 'processing', 'finished', 'failed'))
);

COMMENT ON TABLE admin_member_import_task IS '后台会员中心批量导入任务表';
COMMENT ON COLUMN admin_member_import_task.task_id IS '导入任务业务 ID，对应前端 taskId';
COMMENT ON COLUMN admin_member_import_task.columns_snapshot IS '上传时的列配置快照';
COMMENT ON COLUMN admin_member_import_task.error_rows_snapshot IS '导入校验失败行快照';
COMMENT ON COLUMN admin_member_import_task.submit_payload IS '提交导入时的参数快照';

CREATE INDEX IF NOT EXISTS idx_admin_member_import_task_status
    ON admin_member_import_task (status, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_member_scheme (
    id BIGSERIAL PRIMARY KEY,
    scheme_id VARCHAR(96) NOT NULL,
    scheme_name VARCHAR(128) NOT NULL,
    scheme_status VARCHAR(32) NOT NULL DEFAULT 'enabled',
    effective_at TIMESTAMPTZ NOT NULL,
    expired_at TIMESTAMPTZ,
    growth_policy JSONB NOT NULL DEFAULT '{}'::jsonb,
    points_policy JSONB NOT NULL DEFAULT '{}'::jsonb,
    downgrade_policy VARCHAR(64) NOT NULL DEFAULT 'retain',
    benefit_grant_policy VARCHAR(64) NOT NULL DEFAULT 'autoIssue',
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_member_scheme_id UNIQUE (scheme_id),
    CONSTRAINT ck_admin_member_scheme_status CHECK (scheme_status IN ('enabled', 'disabled')),
    CONSTRAINT ck_admin_member_scheme_time_range CHECK (expired_at IS NULL OR expired_at > effective_at)
);

COMMENT ON TABLE admin_member_scheme IS '后台会员中心单品牌会员方案表';
COMMENT ON COLUMN admin_member_scheme.growth_policy IS '成长值总策略 JSON';
COMMENT ON COLUMN admin_member_scheme.points_policy IS '积分总策略 JSON';
COMMENT ON COLUMN admin_member_scheme.downgrade_policy IS '降级策略';
COMMENT ON COLUMN admin_member_scheme.benefit_grant_policy IS '权益发放策略';

CREATE INDEX IF NOT EXISTS idx_admin_member_scheme_status
    ON admin_member_scheme (scheme_status, updated_at DESC, id DESC)
    WHERE deleted = FALSE;

INSERT INTO admin_member_scheme (
    scheme_id, scheme_name, scheme_status, effective_at, growth_policy, points_policy,
    downgrade_policy, benefit_grant_policy, operator_name, created_by, updated_by
) VALUES (
    'member_default_scheme',
    '默认会员方案',
    'enabled',
    CURRENT_TIMESTAMP,
    '{"growthSource":"paidAmount","linkedGrowthSchemeId":"growth_default_trade"}'::jsonb,
    '{"pointsSource":"paidAmount","pointsExpireMode":"calendarYear"}'::jsonb,
    'retain',
    'autoIssue',
    'system',
    'system',
    'system'
)
ON CONFLICT (scheme_id) DO NOTHING;

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('MEMBER_IMPORT', 'MEMBER', 'MENU', '会员批量导入', '/customer/member/imports', 'member/imports', NULL, NULL,
 NULL, 650, TRUE, 'ENABLED', '会员批量导入任务页面', 'system', 'system'),
('MEMBER_SCHEME', 'MEMBER', 'MENU', '会员方案', '/customer/member/schemes', 'member/schemes', NULL, NULL,
 NULL, 420, TRUE, 'ENABLED', '会员方案配置页面', 'system', 'system'),
('MEMBER_EXPORT', 'MEMBER', 'MENU', '导出记录', '/customer/member/exports', 'member/exports', NULL, NULL,
 NULL, 640, TRUE, 'ENABLED', '会员档案导出任务记录页面', 'system', 'system'),
('MEMBER_BLACKLIST', 'MEMBER', 'MENU', '会员黑名单', '/customer/member/blacklist', 'member/blacklist', NULL, NULL,
 NULL, 630, TRUE, 'ENABLED', '会员黑名单查询和解除页面', 'system', 'system'),
('MEMBER_CHANGE_RECORD', 'MEMBER', 'MENU', '变更记录', '/customer/member/change-records', 'member/change-records', NULL, NULL,
 NULL, 620, TRUE, 'ENABLED', '会员运营变更记录页面', 'system', 'system'),
('API_ADMIN_MEMBER_IMPORT_UPLOAD', 'MEMBER_IMPORT', 'API', '会员导入上传任务接口', NULL, NULL,
 'POST', '/api/admin-config/members/imports/upload', NULL, 329, FALSE, 'ENABLED',
 '创建会员导入上传任务', 'system', 'system'),
('API_ADMIN_MEMBER_IMPORT_SUBMIT', 'MEMBER_IMPORT', 'API', '会员导入提交接口', NULL, NULL,
 'POST', '/api/admin-config/members/imports/**', NULL, 328, FALSE, 'ENABLED',
 '提交会员导入任务', 'system', 'system'),
('API_ADMIN_MEMBER_IMPORT_READ', 'MEMBER_IMPORT', 'API', '会员导入任务查询接口', NULL, NULL,
 'GET', '/api/admin-config/members/imports/**', NULL, 327, FALSE, 'ENABLED',
 '查询会员导入任务和错误行', 'system', 'system'),
('API_ADMIN_MEMBER_SCHEME_READ', 'MEMBER_SCHEME', 'API', '会员方案查询接口', NULL, NULL,
 'GET', '/api/admin-config/members/schemes/**', NULL, 326, FALSE, 'ENABLED',
 '查询会员方案列表和详情', 'system', 'system'),
('API_ADMIN_MEMBER_SCHEME_WRITE', 'MEMBER_SCHEME', 'API', '会员方案保存接口', NULL, NULL,
 'POST', '/api/admin-config/members/schemes/**', NULL, 325, FALSE, 'ENABLED',
 '新增会员方案', 'system', 'system'),
('API_ADMIN_MEMBER_SCHEME_UPDATE', 'MEMBER_SCHEME', 'API', '会员方案编辑接口', NULL, NULL,
 'PUT', '/api/admin-config/members/schemes/**', NULL, 324, FALSE, 'ENABLED',
 '编辑会员方案', 'system', 'system')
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
    'MEMBER_IMPORT',
    'MEMBER_SCHEME',
    'MEMBER_EXPORT',
    'MEMBER_BLACKLIST',
    'MEMBER_CHANGE_RECORD',
    'API_ADMIN_MEMBER_IMPORT_UPLOAD',
    'API_ADMIN_MEMBER_IMPORT_SUBMIT',
    'API_ADMIN_MEMBER_IMPORT_READ',
    'API_ADMIN_MEMBER_SCHEME_READ',
    'API_ADMIN_MEMBER_SCHEME_WRITE',
    'API_ADMIN_MEMBER_SCHEME_UPDATE'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
