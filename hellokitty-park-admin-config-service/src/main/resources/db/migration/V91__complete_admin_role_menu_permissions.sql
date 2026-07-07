INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('ORDER_WORKBENCH', 'ORDER_CENTER', 'MENU', '订单工作台', '/trade/order/workbench', 'order/workbench',
 NULL, NULL, 'layout-dashboard', 520, TRUE, 'ENABLED', '订单中心工作台入口', 'system', 'system'),
('ORDER_FINANCE_RISK', 'ORDER_CENTER', 'MENU', '财务风控', '/trade/order/finance-risk', 'order/finance-risk',
 NULL, NULL, 'shield-alert', 430, TRUE, 'ENABLED', '订单中心财务风控和对账入口', 'system', 'system')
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
        ('SUPER_ADMIN', 'ORDER_WORKBENCH'),
        ('SUPER_ADMIN', 'ORDER_FINANCE_RISK'),

        ('MALL_OPERATOR', 'DASHBOARD'),
        ('MALL_OPERATOR', 'MALL'),
        ('MALL_OPERATOR', 'MALL_PRODUCT'),
        ('MALL_OPERATOR', 'MALL_CATEGORY'),
        ('MALL_OPERATOR', 'MALL_GIFT'),
        ('MALL_OPERATOR', 'API_ADMIN_MALL_READ'),
        ('MALL_OPERATOR', 'ORDER_CENTER'),
        ('MALL_OPERATOR', 'ORDER_WORKBENCH'),
        ('MALL_OPERATOR', 'ORDER_LIST'),
        ('MALL_OPERATOR', 'API_ADMIN_ORDER_READ'),

        ('HOTEL_OPERATOR', 'DASHBOARD'),
        ('HOTEL_OPERATOR', 'HOTEL'),
        ('HOTEL_OPERATOR', 'HOTEL_PROFILE'),
        ('HOTEL_OPERATOR', 'HOTEL_ROOM'),
        ('HOTEL_OPERATOR', 'HOTEL_INVENTORY'),
        ('HOTEL_OPERATOR', 'HOTEL_RULE'),
        ('HOTEL_OPERATOR', 'API_ADMIN_HOTEL_READ'),
        ('HOTEL_OPERATOR', 'ORDER_CENTER'),
        ('HOTEL_OPERATOR', 'ORDER_WORKBENCH'),
        ('HOTEL_OPERATOR', 'ORDER_LIST'),
        ('HOTEL_OPERATOR', 'API_ADMIN_ORDER_READ'),

        ('TICKET_OPERATOR', 'DASHBOARD'),
        ('TICKET_OPERATOR', 'TICKET'),
        ('TICKET_OPERATOR', 'TICKET_PRODUCT'),
        ('TICKET_OPERATOR', 'TICKET_INVENTORY'),
        ('TICKET_OPERATOR', 'TICKET_RULE'),
        ('TICKET_OPERATOR', 'TICKET_AUDIT'),
        ('TICKET_OPERATOR', 'API_ADMIN_TICKET_READ'),
        ('TICKET_OPERATOR', 'ORDER_CENTER'),
        ('TICKET_OPERATOR', 'ORDER_WORKBENCH'),
        ('TICKET_OPERATOR', 'ORDER_LIST'),
        ('TICKET_OPERATOR', 'API_ADMIN_ORDER_READ'),

        ('CRM_OPERATOR', 'DASHBOARD'),
        ('CRM_OPERATOR', 'MEMBER'),
        ('CRM_OPERATOR', 'MEMBER_PROFILE'),
        ('CRM_OPERATOR', 'MEMBER_BENEFIT'),
        ('CRM_OPERATOR', 'MEMBER_LEVEL'),
        ('CRM_OPERATOR', 'MEMBER_GROWTH'),
        ('CRM_OPERATOR', 'MEMBER_CODE'),
        ('CRM_OPERATOR', 'MEMBER_ADDRESS'),
        ('CRM_OPERATOR', 'MEMBER_SCHEME'),
        ('CRM_OPERATOR', 'API_ADMIN_MEMBER_READ'),

        ('CAIWU_OPERATOR', 'DASHBOARD'),
        ('CAIWU_OPERATOR', 'ORDER_CENTER'),
        ('CAIWU_OPERATOR', 'ORDER_WORKBENCH'),
        ('CAIWU_OPERATOR', 'ORDER_LIST'),
        ('CAIWU_OPERATOR', 'ORDER_FINANCE_RISK'),
        ('CAIWU_OPERATOR', 'API_ADMIN_ORDER_READ'),
        ('CAIWU_OPERATOR', 'API_ADMIN_ORDER_RISK_READ'),
        ('CAIWU_OPERATOR', 'ANALYTICS'),
        ('CAIWU_OPERATOR', 'ANALYTICS_REALTIME'),
        ('CAIWU_OPERATOR', 'ANALYTICS_FUNNEL'),
        ('CAIWU_OPERATOR', 'API_ADMIN_ANALYTICS_READ')
)
INSERT INTO admin_access_role_permission (role_code, permission_code)
SELECT rp.role_code, rp.permission_code
  FROM role_permission rp
  JOIN admin_access_role r ON r.role_code = rp.role_code
  JOIN admin_access_permission p ON p.permission_code = rp.permission_code
 WHERE r.deleted = FALSE
   AND p.deleted = FALSE
ON CONFLICT (role_code, permission_code) DO NOTHING;
