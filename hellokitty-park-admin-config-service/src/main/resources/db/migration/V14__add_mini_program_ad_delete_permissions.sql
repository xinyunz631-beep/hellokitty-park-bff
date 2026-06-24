INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('CONTENT_MINI_PROGRAM_AD_DELETE', 'CONTENT_MINI_PROGRAM_AD', 'BUTTON', '删除广告配置', NULL, NULL, NULL, NULL, NULL, 210, TRUE, 'ENABLED', '小程序广告页面、资源位和广告删除按钮', 'system', 'system'),
('API_ADMIN_MINI_PROGRAM_AD_DELETE', 'CONTENT_MINI_PROGRAM_AD', 'API', '小程序广告删除接口', NULL, NULL, 'DELETE', '/api/content/mini-program/**', NULL, 170, FALSE, 'ENABLED', '小程序广告页面、资源位和广告删除接口', 'system', 'system')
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
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_access_permission.version + 1;

INSERT INTO admin_access_role_permission (role_code, permission_code)
SELECT 'SUPER_ADMIN', permission_code
  FROM admin_access_permission
 WHERE permission_code IN (
    'CONTENT_MINI_PROGRAM_AD_DELETE',
    'API_ADMIN_MINI_PROGRAM_AD_DELETE'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
