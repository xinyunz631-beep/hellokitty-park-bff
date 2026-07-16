DO $$
BEGIN
    IF EXISTS (
        SELECT 1
          FROM admin_access_account
         WHERE account_no = 'ACC_ADMIN_UAT'
    ) AND EXISTS (
        SELECT 1
          FROM admin_access_account
         WHERE account_no = 'ACC_ADMIN'
    ) THEN
        RAISE EXCEPTION 'Cannot rename ACC_ADMIN_UAT because ACC_ADMIN already exists';
    END IF;
END $$;

CREATE TEMPORARY TABLE legacy_uat_admin_account
ON COMMIT DROP
AS
SELECT *
  FROM admin_access_account
 WHERE account_no = 'ACC_ADMIN_UAT';

INSERT INTO admin_access_account (
    account_no,
    username,
    display_name,
    phone,
    email,
    password_hash,
    status,
    super_admin,
    remark,
    last_login_at,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
)
SELECT 'ACC_ADMIN',
       'admin__account_no_migration',
       display_name,
       phone,
       email,
       password_hash,
       status,
       super_admin,
       REPLACE(COALESCE(remark, ''), 'UAT', '生产'),
       last_login_at,
       created_by,
       updated_by,
       created_at,
       updated_at,
       deleted,
       version
  FROM legacy_uat_admin_account;

UPDATE admin_access_account_role
   SET account_no = 'ACC_ADMIN'
 WHERE account_no = 'ACC_ADMIN_UAT';

UPDATE admin_access_login_log
   SET account_no = 'ACC_ADMIN'
 WHERE account_no = 'ACC_ADMIN_UAT';

UPDATE admin_access_operation_audit_log
   SET operator_account_no = 'ACC_ADMIN',
       operator_display_name = REPLACE(
           COALESCE(operator_display_name, 'ACC_ADMIN_UAT/' || operator_username),
           'ACC_ADMIN_UAT',
           'ACC_ADMIN'
       )
 WHERE operator_account_no = 'ACC_ADMIN_UAT'
    OR operator_display_name LIKE '%ACC_ADMIN_UAT%';

UPDATE admin_export_center_task
   SET operator_name = REPLACE(operator_name, 'ACC_ADMIN_UAT', 'ACC_ADMIN'),
       created_by = REPLACE(created_by, 'ACC_ADMIN_UAT', 'ACC_ADMIN'),
       updated_by = REPLACE(updated_by, 'ACC_ADMIN_UAT', 'ACC_ADMIN')
 WHERE operator_name LIKE '%ACC_ADMIN_UAT%'
    OR created_by LIKE '%ACC_ADMIN_UAT%'
    OR updated_by LIKE '%ACC_ADMIN_UAT%';

UPDATE admin_order_export_task
   SET operator_name = REPLACE(operator_name, 'ACC_ADMIN_UAT', 'ACC_ADMIN'),
       created_by = REPLACE(created_by, 'ACC_ADMIN_UAT', 'ACC_ADMIN'),
       updated_by = REPLACE(updated_by, 'ACC_ADMIN_UAT', 'ACC_ADMIN')
 WHERE operator_name LIKE '%ACC_ADMIN_UAT%'
    OR created_by LIKE '%ACC_ADMIN_UAT%'
    OR updated_by LIKE '%ACC_ADMIN_UAT%';

UPDATE admin_order_aftersale
   SET operator_name = REPLACE(operator_name, 'ACC_ADMIN_UAT', 'ACC_ADMIN'),
       payload = REPLACE(payload::text, 'ACC_ADMIN_UAT', 'ACC_ADMIN')::jsonb,
       updated_by = REPLACE(updated_by, 'ACC_ADMIN_UAT', 'ACC_ADMIN'),
       version = version + 1
 WHERE operator_name LIKE '%ACC_ADMIN_UAT%'
    OR payload::text LIKE '%ACC_ADMIN_UAT%'
    OR updated_by LIKE '%ACC_ADMIN_UAT%';

DELETE FROM admin_access_account
 WHERE account_no = 'ACC_ADMIN_UAT';

UPDATE admin_access_account target
   SET username = source.username,
       display_name = source.display_name,
       phone = source.phone,
       email = source.email,
       password_hash = source.password_hash,
       status = source.status,
       super_admin = source.super_admin,
       remark = REPLACE(COALESCE(source.remark, ''), 'UAT', '生产'),
       last_login_at = source.last_login_at,
       created_by = source.created_by,
       updated_by = source.updated_by,
       created_at = source.created_at,
       updated_at = CURRENT_TIMESTAMP,
       deleted = source.deleted,
       version = source.version + 1
  FROM legacy_uat_admin_account source
 WHERE target.account_no = 'ACC_ADMIN';
