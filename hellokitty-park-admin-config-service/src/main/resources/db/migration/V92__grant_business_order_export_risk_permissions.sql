INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('SYSTEM_EXPORTS', 'SYSTEM_CONFIG', 'MENU', '下载中心', '/system/exports', 'system/exports',
 NULL, NULL, 'download', 34, TRUE, 'ENABLED', '后台统一下载中心入口', 'system', 'system')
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

WITH role_permission(role_code, permission_code) AS (
    VALUES
        ('MALL_OPERATOR', 'ORDER_FINANCE_RISK'),
        ('MALL_OPERATOR', 'API_ADMIN_ORDER_RISK_READ'),
        ('MALL_OPERATOR', 'API_ADMIN_ORDER_RISK_UPDATE'),
        ('MALL_OPERATOR', 'API_ADMIN_ORDER_EXPORT'),
        ('MALL_OPERATOR', 'API_ADMIN_ORDER_EXPORT_TASK_READ'),
        ('MALL_OPERATOR', 'API_ADMIN_ORDER_EXPORT_TASK_DOWNLOAD'),
        ('MALL_OPERATOR', 'SYSTEM_EXPORTS'),
        ('MALL_OPERATOR', 'API_ADMIN_EXPORT_CENTER_READ'),
        ('MALL_OPERATOR', 'API_ADMIN_EXPORT_CENTER_DETAIL'),
        ('MALL_OPERATOR', 'API_ADMIN_EXPORT_CENTER_DOWNLOAD'),

        ('HOTEL_OPERATOR', 'ORDER_FINANCE_RISK'),
        ('HOTEL_OPERATOR', 'API_ADMIN_ORDER_RISK_READ'),
        ('HOTEL_OPERATOR', 'API_ADMIN_ORDER_RISK_UPDATE'),
        ('HOTEL_OPERATOR', 'API_ADMIN_ORDER_EXPORT'),
        ('HOTEL_OPERATOR', 'API_ADMIN_ORDER_EXPORT_TASK_READ'),
        ('HOTEL_OPERATOR', 'API_ADMIN_ORDER_EXPORT_TASK_DOWNLOAD'),
        ('HOTEL_OPERATOR', 'SYSTEM_EXPORTS'),
        ('HOTEL_OPERATOR', 'API_ADMIN_EXPORT_CENTER_READ'),
        ('HOTEL_OPERATOR', 'API_ADMIN_EXPORT_CENTER_DETAIL'),
        ('HOTEL_OPERATOR', 'API_ADMIN_EXPORT_CENTER_DOWNLOAD'),

        ('TICKET_OPERATOR', 'ORDER_FINANCE_RISK'),
        ('TICKET_OPERATOR', 'API_ADMIN_ORDER_RISK_READ'),
        ('TICKET_OPERATOR', 'API_ADMIN_ORDER_RISK_UPDATE'),
        ('TICKET_OPERATOR', 'API_ADMIN_ORDER_EXPORT'),
        ('TICKET_OPERATOR', 'API_ADMIN_ORDER_EXPORT_TASK_READ'),
        ('TICKET_OPERATOR', 'API_ADMIN_ORDER_EXPORT_TASK_DOWNLOAD'),
        ('TICKET_OPERATOR', 'SYSTEM_EXPORTS'),
        ('TICKET_OPERATOR', 'API_ADMIN_EXPORT_CENTER_READ'),
        ('TICKET_OPERATOR', 'API_ADMIN_EXPORT_CENTER_DETAIL'),
        ('TICKET_OPERATOR', 'API_ADMIN_EXPORT_CENTER_DOWNLOAD'),

        ('CAIWU_OPERATOR', 'API_ADMIN_ORDER_RISK_UPDATE'),
        ('CAIWU_OPERATOR', 'API_ADMIN_ORDER_EXPORT'),
        ('CAIWU_OPERATOR', 'API_ADMIN_ORDER_EXPORT_TASK_READ'),
        ('CAIWU_OPERATOR', 'API_ADMIN_ORDER_EXPORT_TASK_DOWNLOAD'),
        ('CAIWU_OPERATOR', 'SYSTEM_EXPORTS'),
        ('CAIWU_OPERATOR', 'API_ADMIN_EXPORT_CENTER_READ'),
        ('CAIWU_OPERATOR', 'API_ADMIN_EXPORT_CENTER_DETAIL'),
        ('CAIWU_OPERATOR', 'API_ADMIN_EXPORT_CENTER_DOWNLOAD')
)
INSERT INTO admin_access_role_permission (role_code, permission_code)
SELECT rp.role_code, rp.permission_code
  FROM role_permission rp
  JOIN admin_access_role r ON r.role_code = rp.role_code
  JOIN admin_access_permission p ON p.permission_code = rp.permission_code
 WHERE r.deleted = FALSE
   AND p.deleted = FALSE
ON CONFLICT (role_code, permission_code) DO NOTHING;
