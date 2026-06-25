INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES (
    'API_ADMIN_FILE_IMAGE_UPLOAD',
    'CONTENT',
    'API',
    '管理平台图片上传接口',
    NULL,
    NULL,
    'POST',
    '/api/admin-config/files/images',
    NULL,
    100,
    FALSE,
    'ENABLED',
    'CMS、购票和 CRM 配置共用的图片上传接口',
    'system',
    'system'
)
ON CONFLICT (permission_code) DO UPDATE SET
    parent_code = EXCLUDED.parent_code,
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

INSERT INTO admin_access_role_permission (role_code, permission_code)
SELECT role_code, 'API_ADMIN_FILE_IMAGE_UPLOAD'
  FROM admin_access_role_permission
 WHERE permission_code IN (
    'API_ADMIN_CMS_RESOURCE_WRITE',
    'API_ADMIN_PURCHASE_MENU_WRITE',
    'API_ADMIN_CRM_BENEFIT_WRITE',
    'API_ADMIN_CRM_P1_ITEM_WRITE'
 )
GROUP BY role_code
ON CONFLICT (role_code, permission_code) DO NOTHING;

INSERT INTO admin_access_role_permission (role_code, permission_code)
VALUES ('SUPER_ADMIN', 'API_ADMIN_FILE_IMAGE_UPLOAD')
ON CONFLICT (role_code, permission_code) DO NOTHING;
