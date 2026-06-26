ALTER TABLE admin_member_export_task
    ADD COLUMN IF NOT EXISTS total_count BIGINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN admin_member_export_task.total_count IS '导出任务按筛选条件匹配的数据量，供下载中心列表展示';

ALTER TABLE admin_order_export_task
    ADD COLUMN IF NOT EXISTS total_count BIGINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN admin_order_export_task.total_count IS '导出任务按筛选条件匹配的数据量，供订单导出列表展示';
