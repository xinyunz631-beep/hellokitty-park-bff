ALTER TABLE admin_marketing_coupon_export_task
    DROP CONSTRAINT IF EXISTS ck_admin_marketing_coupon_export_type;

ALTER TABLE admin_marketing_coupon_export_task
    ADD CONSTRAINT ck_admin_marketing_coupon_export_type CHECK (
        export_type IN ('coupon_instance', 'issue_failure')
    );

COMMENT ON COLUMN admin_marketing_coupon_export_task.export_type IS
    '导出类型：coupon_instance 优惠券实例，issue_failure 发券失败行';
