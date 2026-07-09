ALTER TABLE admin_ticket_product
    DROP CONSTRAINT IF EXISTS ck_admin_ticket_product_type;

ALTER TABLE admin_ticket_product
    ADD CONSTRAINT ck_admin_ticket_product_type
        CHECK (product_type IN (
            'singleDay',
            'annualPass',
            'combo',
            'night',
            'channel',
            'monthPass',
            'activityPass',
            'multiUseCard'
        ));

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('API_ADMIN_TICKET_INVENTORY_BATCH_UPDATE', 'TICKET_INVENTORY', 'API', '票务库存批量更新接口', NULL, NULL,
 'POST', '/api/admin-config/ticket/inventory/batch', NULL, 215, FALSE, 'ENABLED',
 '票务批量价格库存接口，仅更新已存在库存日历记录', 'system', 'system')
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
VALUES ('SUPER_ADMIN', 'API_ADMIN_TICKET_INVENTORY_BATCH_UPDATE')
ON CONFLICT (role_code, permission_code) DO NOTHING;
