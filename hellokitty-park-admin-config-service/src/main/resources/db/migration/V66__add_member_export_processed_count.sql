ALTER TABLE admin_member_export_task
    ADD COLUMN IF NOT EXISTS processed_count BIGINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN admin_member_export_task.processed_count IS '导出任务已处理行数，供实时进度展示';
