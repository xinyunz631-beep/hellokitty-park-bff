INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by
) VALUES
('API_ADMIN_ACCESS_AUDIT_READ', 'ACCESS_GOVERNANCE', 'API', '权限审计兼容查询接口', NULL, NULL, 'GET', '/api/admin-config/access/audits/**', NULL, 58, FALSE, 'ENABLED', '兼容前端权限审计工作台 /access/audits 查询接口', 'system')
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
 WHERE permission_code = 'API_ADMIN_ACCESS_AUDIT_READ'
ON CONFLICT (role_code, permission_code) DO NOTHING;
