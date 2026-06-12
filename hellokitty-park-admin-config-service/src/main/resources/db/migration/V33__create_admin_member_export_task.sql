CREATE TABLE IF NOT EXISTS admin_member_export_task (
    id BIGSERIAL PRIMARY KEY,
    task_id VARCHAR(96) NOT NULL,
    task_name VARCHAR(160) NOT NULL,
    export_type VARCHAR(32) NOT NULL DEFAULT 'profiles',
    export_format VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'queued',
    time_range_start_at TIMESTAMPTZ,
    time_range_end_at TIMESTAMPTZ,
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
    CONSTRAINT uk_admin_member_export_task_id UNIQUE (task_id),
    CONSTRAINT ck_admin_member_export_type CHECK (export_type IN ('profiles')),
    CONSTRAINT ck_admin_member_export_format CHECK (export_format IN ('xlsx', 'csv')),
    CONSTRAINT ck_admin_member_export_status CHECK (status IN ('queued', 'processing', 'finished', 'failed')),
    CONSTRAINT ck_admin_member_export_time_range CHECK (
        time_range_start_at IS NULL
        OR time_range_end_at IS NULL
        OR time_range_end_at > time_range_start_at
    )
);

COMMENT ON TABLE admin_member_export_task IS '后台会员中心档案导出任务表，支撑导出创建、列表和下载';
COMMENT ON COLUMN admin_member_export_task.id IS '自增主键';
COMMENT ON COLUMN admin_member_export_task.task_id IS '导出任务业务 ID，对应前端 taskId';
COMMENT ON COLUMN admin_member_export_task.task_name IS '导出任务名称';
COMMENT ON COLUMN admin_member_export_task.export_type IS '导出类型：profiles 会员档案';
COMMENT ON COLUMN admin_member_export_task.export_format IS '导出格式：xlsx/csv';
COMMENT ON COLUMN admin_member_export_task.status IS '任务状态：queued/processing/finished/failed';
COMMENT ON COLUMN admin_member_export_task.time_range_start_at IS '导出筛选 startAt 解析后的开始时间，可为空';
COMMENT ON COLUMN admin_member_export_task.time_range_end_at IS '导出筛选 endAt 解析后的结束时间，可为空';
COMMENT ON COLUMN admin_member_export_task.operator_name IS '创建导出任务的操作人展示名，对应前端 operator';
COMMENT ON COLUMN admin_member_export_task.download_url IS '导出文件下载地址，对应前端 downloadUrl';
COMMENT ON COLUMN admin_member_export_task.file_path IS '导出文件服务端存储路径，不直接暴露为下载 URL';
COMMENT ON COLUMN admin_member_export_task.failure_reason IS '任务失败原因';
COMMENT ON COLUMN admin_member_export_task.filters_snapshot IS '创建导出时的会员档案筛选条件快照';
COMMENT ON COLUMN admin_member_export_task.columns_snapshot IS '创建导出时的 columns 原始快照';
COMMENT ON COLUMN admin_member_export_task.started_at IS '任务开始处理时间';
COMMENT ON COLUMN admin_member_export_task.finished_at IS '任务完成时间，对应前端 finishedAt';
COMMENT ON COLUMN admin_member_export_task.expires_at IS '下载链接或导出文件过期时间';
COMMENT ON COLUMN admin_member_export_task.created_by IS '创建人账号';
COMMENT ON COLUMN admin_member_export_task.updated_by IS '更新人账号';
COMMENT ON COLUMN admin_member_export_task.created_at IS '创建时间，对应前端 createdAt';
COMMENT ON COLUMN admin_member_export_task.updated_at IS '更新时间';
COMMENT ON COLUMN admin_member_export_task.deleted IS '逻辑删除标记';
COMMENT ON COLUMN admin_member_export_task.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_admin_member_export_task_status
    ON admin_member_export_task (status, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_member_export_task_time_range
    ON admin_member_export_task (time_range_start_at, time_range_end_at, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_member_export_task_operator
    ON admin_member_export_task (operator_name, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_member_export_task_filters
    ON admin_member_export_task USING GIN (filters_snapshot)
    WHERE deleted = FALSE;

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('API_ADMIN_MEMBER_EXPORT_CREATE', 'MEMBER_PROFILE', 'API', '会员档案导出创建接口', NULL, NULL,
 'POST', '/api/admin-config/members/profiles/export', NULL, 328, FALSE, 'ENABLED',
 '会员中心档案导出任务创建，创建 queued 任务等待异步 worker 生成文件', 'system', 'system'),
('API_ADMIN_MEMBER_EXPORT_TASK_READ', 'MEMBER_PROFILE', 'API', '会员档案导出任务列表接口', NULL, NULL,
 'GET', '/api/admin-config/members/profiles/export-tasks', NULL, 327, FALSE, 'ENABLED',
 '会员中心档案导出任务列表，返回状态、筛选快照和下载文件状态', 'system', 'system'),
('API_ADMIN_MEMBER_EXPORT_TASK_DOWNLOAD', 'MEMBER_PROFILE', 'API', '会员档案导出任务下载接口', NULL, NULL,
 'GET', '/api/admin-config/members/profiles/export-tasks/**', NULL, 326, FALSE, 'ENABLED',
 '会员中心档案导出任务下载，文件未生成时返回业务错误', 'system', 'system')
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
('SUPER_ADMIN', 'API_ADMIN_MEMBER_EXPORT_CREATE'),
('SUPER_ADMIN', 'API_ADMIN_MEMBER_EXPORT_TASK_READ'),
('SUPER_ADMIN', 'API_ADMIN_MEMBER_EXPORT_TASK_DOWNLOAD')
ON CONFLICT (role_code, permission_code) DO NOTHING;
