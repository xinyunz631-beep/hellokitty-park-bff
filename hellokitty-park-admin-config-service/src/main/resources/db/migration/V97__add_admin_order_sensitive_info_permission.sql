INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('ORDER_SENSITIVE_VIEW', 'ORDER_LIST', 'BUTTON', '查看订单敏感信息', NULL, NULL,
 NULL, NULL, NULL, 395, TRUE, 'ENABLED', '票务订单手机号和证件号明文查看按钮', 'system', 'system'),
('API_ADMIN_ORDER_SENSITIVE_READ', 'ORDER_LIST', 'API', '订单敏感信息查看接口', NULL, NULL,
 'POST', '/api/admin-config/orders/*/sensitive-info/*/reveal', NULL, 394, FALSE, 'ENABLED',
 '仅允许有权票务运营人员按单字段查看订单敏感信息，调用写入专用审计', 'system', 'system')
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
        ('SUPER_ADMIN', 'ORDER_SENSITIVE_VIEW'),
        ('SUPER_ADMIN', 'API_ADMIN_ORDER_SENSITIVE_READ'),
        ('TICKET_OPERATOR', 'ORDER_SENSITIVE_VIEW'),
        ('TICKET_OPERATOR', 'API_ADMIN_ORDER_SENSITIVE_READ')
)
INSERT INTO admin_access_role_permission (role_code, permission_code)
SELECT rp.role_code, rp.permission_code
  FROM role_permission rp
  JOIN admin_access_role r ON r.role_code = rp.role_code
  JOIN admin_access_permission p ON p.permission_code = rp.permission_code
 WHERE r.deleted = FALSE
   AND p.deleted = FALSE
ON CONFLICT (role_code, permission_code) DO NOTHING;
