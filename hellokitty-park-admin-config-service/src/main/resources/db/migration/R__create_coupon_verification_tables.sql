CREATE TABLE IF NOT EXISTS admin_coupon_verification (
    id BIGSERIAL PRIMARY KEY,
    verification_no VARCHAR(64) NOT NULL UNIQUE,
    coupon_code VARCHAR(256) NOT NULL UNIQUE,
    coupon_name VARCHAR(255) NOT NULL DEFAULT '',
    status VARCHAR(32) NOT NULL,
    operator_account_no VARCHAR(64) NOT NULL,
    operator_name VARCHAR(128) NOT NULL,
    device_no VARCHAR(128) NOT NULL,
    vendor_code VARCHAR(64) NOT NULL DEFAULT '',
    vendor_message VARCHAR(512) NOT NULL DEFAULT '',
    vendor_transaction VARCHAR(128) NOT NULL DEFAULT '',
    vendor_reference VARCHAR(128) NOT NULL DEFAULT '',
    message VARCHAR(512) NOT NULL DEFAULT '',
    attempt_count INTEGER NOT NULL DEFAULT 1,
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE admin_coupon_verification IS '商米核销应用 CRM 券码核销记录';
COMMENT ON COLUMN admin_coupon_verification.verification_no IS '我方核销流水号';
COMMENT ON COLUMN admin_coupon_verification.coupon_code IS '扫描到的 CRM 券码';
COMMENT ON COLUMN admin_coupon_verification.status IS 'PROCESSING、SUCCESS、FAILED';
COMMENT ON COLUMN admin_coupon_verification.device_no IS '商米核销设备编号';

CREATE INDEX IF NOT EXISTS idx_admin_coupon_verification_operator_time
    ON admin_coupon_verification (operator_account_no, updated_at DESC);

CREATE INDEX IF NOT EXISTS idx_admin_coupon_verification_device_time
    ON admin_coupon_verification (device_no, updated_at DESC);

CREATE INDEX IF NOT EXISTS idx_admin_coupon_verification_status_time
    ON admin_coupon_verification (status, updated_at DESC);

CREATE INDEX IF NOT EXISTS idx_admin_coupon_verification_vendor_reference
    ON admin_coupon_verification (vendor_reference)
    WHERE vendor_reference <> '';

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
(
    'API_ADMIN_COUPON_VERIFY',
    NULL,
    'API',
    '核销应用券码核销接口',
    NULL,
    NULL,
    'POST',
    '/api/admin-config/coupon-verifications/verify',
    NULL,
    100,
    FALSE,
    'ENABLED',
    '商米核销应用核销 CRM 券并上报深大券订单',
    'system',
    'system'
),
(
    'API_ADMIN_COUPON_RECORD_READ',
    NULL,
    'API',
    '核销应用记录查询接口',
    NULL,
    NULL,
    'GET',
    '/api/admin-config/coupon-verifications',
    NULL,
    90,
    FALSE,
    'ENABLED',
    '商米核销应用按设备号查询核销记录',
    'system',
    'system'
)
ON CONFLICT (permission_code) DO UPDATE SET
    permission_type = EXCLUDED.permission_type,
    permission_name = EXCLUDED.permission_name,
    api_method = EXCLUDED.api_method,
    api_path = EXCLUDED.api_path,
    sort_order = EXCLUDED.sort_order,
    visible = EXCLUDED.visible,
    status = EXCLUDED.status,
    description = EXCLUDED.description,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_access_permission.version + 1;

INSERT INTO admin_access_role (
    role_code, role_name, role_type, data_scope, sort_order, status, description, created_by, updated_by
) VALUES (
    'VERIFIER_OPERATOR',
    '核销操作员',
    'CUSTOM',
    'SELF',
    500,
    'ENABLED',
    '商米核销应用账号角色',
    'system',
    'system'
)
ON CONFLICT (role_code) DO UPDATE SET
    role_name = EXCLUDED.role_name,
    data_scope = EXCLUDED.data_scope,
    status = EXCLUDED.status,
    description = EXCLUDED.description,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_access_role.version + 1;

INSERT INTO admin_access_role_permission (role_code, permission_code)
VALUES
('SUPER_ADMIN', 'API_ADMIN_COUPON_VERIFY'),
('SUPER_ADMIN', 'API_ADMIN_COUPON_RECORD_READ'),
('VERIFIER_OPERATOR', 'API_ADMIN_COUPON_VERIFY'),
('VERIFIER_OPERATOR', 'API_ADMIN_COUPON_RECORD_READ')
ON CONFLICT (role_code, permission_code) DO NOTHING;
