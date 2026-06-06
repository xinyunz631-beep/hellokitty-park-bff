INSERT INTO admin_access_account (
    account_no,
    username,
    display_name,
    password_hash,
    status,
    super_admin,
    remark,
    created_by,
    updated_by,
    deleted
) VALUES (
    'ACC_ADMIN_UAT',
    'admin',
    '超级管理员',
    'PBKDF2WithHmacSHA256$120000$ULubjg_YiRcyWakpNjizGQ$LOUElJ50RymvSn6MONXG9sIV1RLnLyr1C9ID43IMHOg',
    'ENABLED',
    TRUE,
    'UAT 简单管理账号',
    'system',
    'system',
    FALSE
)
ON CONFLICT (username) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    password_hash = EXCLUDED.password_hash,
    status = EXCLUDED.status,
    super_admin = EXCLUDED.super_admin,
    remark = EXCLUDED.remark,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_access_account.version + 1;

INSERT INTO admin_access_account_role (account_no, role_code)
SELECT account_no, 'SUPER_ADMIN'
  FROM admin_access_account
 WHERE username = 'admin'
   AND deleted = FALSE
ON CONFLICT (account_no, role_code) DO NOTHING;
