CREATE TABLE IF NOT EXISTS admin_marketing_coupon_export_task (
    id BIGSERIAL PRIMARY KEY,
    task_id VARCHAR(96) NOT NULL,
    task_name VARCHAR(160) NOT NULL,
    export_type VARCHAR(32) NOT NULL DEFAULT 'coupon_instance',
    export_format VARCHAR(16) NOT NULL DEFAULT 'xlsx',
    status VARCHAR(32) NOT NULL DEFAULT 'queued',
    total_count BIGINT NOT NULL DEFAULT 0,
    filters_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    columns_snapshot JSONB NOT NULL DEFAULT '[]'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    download_url VARCHAR(1024),
    file_path VARCHAR(1024),
    failure_reason VARCHAR(1024),
    started_at TIMESTAMPTZ,
    finished_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_marketing_coupon_export_task_id UNIQUE (task_id),
    CONSTRAINT ck_admin_marketing_coupon_export_type CHECK (export_type IN ('coupon_instance')),
    CONSTRAINT ck_admin_marketing_coupon_export_format CHECK (export_format IN ('xlsx', 'csv')),
    CONSTRAINT ck_admin_marketing_coupon_export_status CHECK (status IN ('queued', 'processing', 'finished', 'failed')),
    CONSTRAINT ck_admin_marketing_coupon_export_total CHECK (total_count >= 0)
);

COMMENT ON TABLE admin_marketing_coupon_export_task IS '后台营销中心优惠券实例导出任务表，记录筛选快照和异步文件状态';
COMMENT ON COLUMN admin_marketing_coupon_export_task.task_id IS '导出任务业务 ID，对应前端 taskId/exportTaskNo';
COMMENT ON COLUMN admin_marketing_coupon_export_task.export_type IS '导出类型：coupon_instance 优惠券实例';
COMMENT ON COLUMN admin_marketing_coupon_export_task.status IS '任务状态：queued/processing/finished/failed';
COMMENT ON COLUMN admin_marketing_coupon_export_task.total_count IS '创建任务时按筛选条件匹配的真实券实例数量';
COMMENT ON COLUMN admin_marketing_coupon_export_task.filters_snapshot IS '创建导出时的券实例筛选条件快照';
COMMENT ON COLUMN admin_marketing_coupon_export_task.columns_snapshot IS '创建导出时的 columns 原始快照';

CREATE INDEX IF NOT EXISTS idx_admin_marketing_coupon_export_status
    ON admin_marketing_coupon_export_task (status, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_marketing_coupon_export_operator
    ON admin_marketing_coupon_export_task (operator_name, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_marketing_coupon_export_filters
    ON admin_marketing_coupon_export_task USING GIN (filters_snapshot);
