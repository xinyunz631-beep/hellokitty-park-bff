ALTER TABLE admin_member_export_task
    DROP CONSTRAINT IF EXISTS ck_admin_member_export_type;

ALTER TABLE admin_member_export_task
    ADD CONSTRAINT ck_admin_member_export_type CHECK (
        export_type IN ('profile', 'profiles', 'address', 'code', 'change', 'blacklist', 'asset')
    );

COMMENT ON COLUMN admin_member_export_task.export_type IS '导出类型：profile/profiles 会员档案，address 地址，code 会员码，change 变更记录，blacklist 黑名单，asset 会员资产';

CREATE INDEX IF NOT EXISTS idx_admin_member_export_task_type_status
    ON admin_member_export_task (export_type, status, created_at DESC, id DESC)
    WHERE deleted = FALSE;
