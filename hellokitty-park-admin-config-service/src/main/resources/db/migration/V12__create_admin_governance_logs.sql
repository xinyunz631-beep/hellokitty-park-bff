CREATE TABLE IF NOT EXISTS admin_access_login_log (
    id BIGSERIAL PRIMARY KEY,
    login_id VARCHAR(64) NOT NULL UNIQUE,
    username VARCHAR(64) NOT NULL,
    account_no VARCHAR(64),
    display_name VARCHAR(128),
    success BOOLEAN NOT NULL,
    error_code VARCHAR(128),
    error_message VARCHAR(512),
    client_ip VARCHAR(64),
    user_agent VARCHAR(512),
    login_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE admin_access_login_log IS '后台管理平台登录日志';
COMMENT ON COLUMN admin_access_login_log.login_id IS '登录日志编号';
COMMENT ON COLUMN admin_access_login_log.username IS '登录时提交的用户名';
COMMENT ON COLUMN admin_access_login_log.account_no IS '登录成功后关联的账号编号，失败时可能为空';
COMMENT ON COLUMN admin_access_login_log.success IS '是否登录成功';
COMMENT ON COLUMN admin_access_login_log.client_ip IS '客户端 IP';
COMMENT ON COLUMN admin_access_login_log.user_agent IS '客户端设备和浏览器标识';

CREATE INDEX IF NOT EXISTS idx_admin_access_login_log_time
    ON admin_access_login_log (login_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_admin_access_login_log_account_time
    ON admin_access_login_log (account_no, login_at DESC)
    WHERE account_no IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_admin_access_login_log_success_time
    ON admin_access_login_log (success, login_at DESC);

CREATE TABLE IF NOT EXISTS admin_access_operation_audit_log (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(64) NOT NULL UNIQUE,
    operator_account_no VARCHAR(64) NOT NULL,
    operator_username VARCHAR(64) NOT NULL,
    operator_display_name VARCHAR(128),
    action VARCHAR(32) NOT NULL,
    object_type VARCHAR(128) NOT NULL,
    object_id VARCHAR(256),
    request_method VARCHAR(16) NOT NULL,
    request_path VARCHAR(512) NOT NULL,
    request_query VARCHAR(1024),
    http_status INTEGER,
    success BOOLEAN NOT NULL,
    error_code VARCHAR(128),
    error_message VARCHAR(512),
    client_ip VARCHAR(64),
    user_agent VARCHAR(512),
    trace_id VARCHAR(64),
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    duration_ms BIGINT
);

COMMENT ON TABLE admin_access_operation_audit_log IS '后台管理平台操作审计日志';
COMMENT ON COLUMN admin_access_operation_audit_log.audit_id IS '操作审计日志编号';
COMMENT ON COLUMN admin_access_operation_audit_log.operator_account_no IS '操作人账号编号';
COMMENT ON COLUMN admin_access_operation_audit_log.action IS '操作动作，通常为 HTTP 方法';
COMMENT ON COLUMN admin_access_operation_audit_log.object_type IS '操作对象类型，根据请求路径解析';
COMMENT ON COLUMN admin_access_operation_audit_log.object_id IS '操作对象编号，根据路径最后一段解析';
COMMENT ON COLUMN admin_access_operation_audit_log.trace_id IS '请求链路追踪 ID';

CREATE INDEX IF NOT EXISTS idx_admin_access_audit_log_time
    ON admin_access_operation_audit_log (occurred_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_admin_access_audit_log_operator_time
    ON admin_access_operation_audit_log (operator_account_no, occurred_at DESC);
CREATE INDEX IF NOT EXISTS idx_admin_access_audit_log_object_time
    ON admin_access_operation_audit_log (object_type, object_id, occurred_at DESC);
CREATE INDEX IF NOT EXISTS idx_admin_access_audit_log_success_time
    ON admin_access_operation_audit_log (success, occurred_at DESC);

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by
) VALUES
('ACCESS_GOVERNANCE', 'ACCESS', 'MENU', '后台治理', '/admin/access/governance', 'admin/access/governance/index', NULL, NULL, 'file-clock', 50, TRUE, 'ENABLED', '后台操作审计和登录日志', 'system'),
('ACCESS_GOVERNANCE_AUDIT', 'ACCESS_GOVERNANCE', 'BUTTON', '操作审计查询', NULL, NULL, NULL, NULL, NULL, 50, TRUE, 'ENABLED', '查询后台操作审计日志', 'system'),
('ACCESS_GOVERNANCE_LOGIN', 'ACCESS_GOVERNANCE', 'BUTTON', '登录日志查询', NULL, NULL, NULL, NULL, NULL, 40, TRUE, 'ENABLED', '查询后台登录成功和失败日志', 'system'),
('API_ADMIN_ACCESS_GOVERNANCE_READ', 'ACCESS_GOVERNANCE', 'API', '后台治理查询接口', NULL, NULL, 'GET', '/api/admin-config/access/governance/**', NULL, 60, FALSE, 'ENABLED', '操作审计、登录日志列表和详情查询接口', 'system')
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
    updated_by = 'system',
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_access_permission.version + 1;

INSERT INTO admin_access_role_permission (role_code, permission_code)
SELECT 'SUPER_ADMIN', permission_code
  FROM admin_access_permission
 WHERE permission_code IN (
    'ACCESS_GOVERNANCE',
    'ACCESS_GOVERNANCE_AUDIT',
    'ACCESS_GOVERNANCE_LOGIN',
    'API_ADMIN_ACCESS_GOVERNANCE_READ'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
