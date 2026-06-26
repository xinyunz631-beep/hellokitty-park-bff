ALTER TABLE admin_export_center_task
    ADD COLUMN IF NOT EXISTS file_size_bytes BIGINT;

COMMENT ON COLUMN admin_export_center_task.file_size_bytes IS '导出文件字节数，供前端下载进度条使用';

ALTER TABLE admin_member_export_task
    ADD COLUMN IF NOT EXISTS file_size_bytes BIGINT;

COMMENT ON COLUMN admin_member_export_task.file_size_bytes IS '导出文件字节数，供前端下载进度条使用';

ALTER TABLE admin_order_export_task
    ADD COLUMN IF NOT EXISTS file_size_bytes BIGINT;

COMMENT ON COLUMN admin_order_export_task.file_size_bytes IS '导出文件字节数，供前端下载进度条使用';

ALTER TABLE admin_marketing_coupon_export_task
    ADD COLUMN IF NOT EXISTS file_size_bytes BIGINT;

COMMENT ON COLUMN admin_marketing_coupon_export_task.file_size_bytes IS '导出文件字节数，供前端下载进度条使用';

ALTER TABLE admin_third_party_coupon_export_task
    ADD COLUMN IF NOT EXISTS file_size_bytes BIGINT;

COMMENT ON COLUMN admin_third_party_coupon_export_task.file_size_bytes IS '导出文件字节数，供前端下载进度条使用';
