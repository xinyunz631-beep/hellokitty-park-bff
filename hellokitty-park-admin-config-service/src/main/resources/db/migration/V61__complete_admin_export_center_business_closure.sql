CREATE TABLE IF NOT EXISTS admin_export_center_task (
    id BIGSERIAL PRIMARY KEY,
    task_id VARCHAR(96) NOT NULL,
    task_name VARCHAR(160) NOT NULL,
    biz_domain VARCHAR(64) NOT NULL,
    source_module VARCHAR(96) NOT NULL DEFAULT 'admin-export-center',
    export_object VARCHAR(96) NOT NULL,
    export_format VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'queued',
    total_count BIGINT NOT NULL DEFAULT 0,
    file_name VARCHAR(255),
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    download_url VARCHAR(1024),
    file_path VARCHAR(1024),
    failure_reason VARCHAR(1024),
    filters_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    columns_snapshot JSONB NOT NULL DEFAULT '[]'::jsonb,
    started_at TIMESTAMPTZ,
    finished_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_export_center_task_id UNIQUE (task_id),
    CONSTRAINT ck_admin_export_center_format CHECK (export_format IN ('xlsx', 'csv')),
    CONSTRAINT ck_admin_export_center_status CHECK (status IN ('queued', 'processing', 'finished', 'failed'))
);

COMMENT ON TABLE admin_export_center_task IS '后台统一导出下载中心通用任务表';
COMMENT ON COLUMN admin_export_center_task.biz_domain IS '业务域：order/ticket/mall/hotel/audit 等';
COMMENT ON COLUMN admin_export_center_task.export_object IS '导出对象，使用前端契约 camelCase 值';
COMMENT ON COLUMN admin_export_center_task.filters_snapshot IS '创建导出时的筛选快照';
COMMENT ON COLUMN admin_export_center_task.columns_snapshot IS '创建导出时的字段快照';

CREATE INDEX IF NOT EXISTS idx_admin_export_center_task_query
    ON admin_export_center_task (biz_domain, export_object, status, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_export_center_task_operator
    ON admin_export_center_task (operator_name, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_export_center_task_filters
    ON admin_export_center_task USING GIN (filters_snapshot)
    WHERE deleted = FALSE;

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('API_ADMIN_EXPORT_CENTER_READ', 'SYSTEM_CONFIG', 'API', '导出下载中心查询接口', NULL, NULL,
 'GET', '/api/admin-config/export-center/**', NULL, 64, FALSE, 'ENABLED',
 '导出下载中心任务、详情、字段选项和文件查询接口', 'system', 'system'),
('API_ADMIN_EXPORT_CENTER_DETAIL', 'SYSTEM_CONFIG', 'API', '导出下载中心详情接口', NULL, NULL,
 'GET', '/api/admin-config/export-center/tasks/*', NULL, 63, FALSE, 'ENABLED',
 '导出下载中心任务详情接口', 'system', 'system'),
('API_ADMIN_EXPORT_CENTER_DOWNLOAD', 'SYSTEM_CONFIG', 'API', '导出下载中心下载接口', NULL, NULL,
 'GET', '/api/admin-config/export-center/tasks/*/download', NULL, 62, FALSE, 'ENABLED',
 '导出下载中心下载地址查询接口', 'system', 'system'),
('API_ADMIN_EXPORT_CENTER_CREATE', 'SYSTEM_CONFIG', 'API', '导出下载中心创建接口', NULL, NULL,
 'POST', '/api/admin-config/export-center/tasks', NULL, 54, FALSE, 'ENABLED',
 '业务页通过统一导出中心创建导出任务', 'system', 'system'),
('API_ADMIN_EXPORT_CENTER_ESTIMATE', 'SYSTEM_CONFIG', 'API', '导出下载中心预估接口', NULL, NULL,
 'POST', '/api/admin-config/export-center/estimate', NULL, 53, FALSE, 'ENABLED',
 '导出任务创建前数量和敏感字段预估接口', 'system', 'system'),
('API_ADMIN_EXPORT_CENTER_RETRY', 'SYSTEM_CONFIG', 'API', '导出下载中心重试接口', NULL, NULL,
 'POST', '/api/admin-config/export-center/tasks/**', NULL, 52, FALSE, 'ENABLED',
 '失败导出任务重试接口', 'system', 'system')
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
VALUES
('SUPER_ADMIN', 'API_ADMIN_EXPORT_CENTER_READ'),
('SUPER_ADMIN', 'API_ADMIN_EXPORT_CENTER_DETAIL'),
('SUPER_ADMIN', 'API_ADMIN_EXPORT_CENTER_DOWNLOAD'),
('SUPER_ADMIN', 'API_ADMIN_EXPORT_CENTER_CREATE'),
('SUPER_ADMIN', 'API_ADMIN_EXPORT_CENTER_ESTIMATE'),
('SUPER_ADMIN', 'API_ADMIN_EXPORT_CENTER_RETRY')
ON CONFLICT (role_code, permission_code) DO NOTHING;
