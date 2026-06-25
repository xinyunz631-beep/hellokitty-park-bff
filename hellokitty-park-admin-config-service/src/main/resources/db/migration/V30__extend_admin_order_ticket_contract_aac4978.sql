CREATE TABLE IF NOT EXISTS park_order_fulfillment (
    id BIGSERIAL PRIMARY KEY,
    fulfillment_no VARCHAR(64) NOT NULL UNIQUE,
    order_no VARCHAR(64) NOT NULL,
    line_no VARCHAR(64),
    scene_type VARCHAR(32) NOT NULL,
    fulfillment_type VARCHAR(32) NOT NULL,
    fulfillment_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    vendor VARCHAR(32),
    vendor_order_no VARCHAR(128),
    voucher_code VARCHAR(256),
    voucher_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    error_message VARCHAR(512),
    fulfilled_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT fk_park_order_fulfillment_order
        FOREIGN KEY (order_no) REFERENCES park_order (order_no) ON DELETE CASCADE,
    CONSTRAINT ck_park_order_fulfillment_scene CHECK (scene_type IN ('TICKET', 'MALL', 'DINING', 'HOTEL')),
    CONSTRAINT ck_park_order_fulfillment_status CHECK (fulfillment_status IN ('PENDING', 'PROCESSING', 'SUCCESS', 'FAILED', 'CANCELED', 'REFUNDED'))
);

COMMENT ON TABLE park_order_fulfillment IS '订单履约表，记录智游宝票务发码、酒店内部确认、商城发货或自提状态';

CREATE INDEX IF NOT EXISTS idx_park_order_fulfillment_order
    ON park_order_fulfillment (order_no, fulfillment_status);

CREATE INDEX IF NOT EXISTS idx_park_order_fulfillment_vendor_order
    ON park_order_fulfillment (vendor, vendor_order_no);

CREATE INDEX IF NOT EXISTS idx_park_order_fulfillment_scene_time
    ON park_order_fulfillment (scene_type, fulfillment_status, updated_at DESC);

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('API_ADMIN_ORDER_RISK_READ', NULL, 'API', '订单风险列表接口', NULL, NULL,
 'GET', '/api/admin-config/orders/risks', NULL, 260, FALSE, 'ENABLED',
 '订单中心财务风控风险列表，当前返回空分页等待风险表落库', 'system', 'system'),
('API_ADMIN_ORDER_RISK_UPDATE', NULL, 'API', '订单风险处理接口', NULL, NULL,
 'PATCH', '/api/admin-config/orders/risks/**', NULL, 259, FALSE, 'ENABLED',
 '订单中心财务风控风险处理，当前返回业务错误等待风险表落库', 'system', 'system'),
('API_ADMIN_ORDER_EXPORT_TASK_READ', NULL, 'API', '订单对账导出任务列表接口', NULL, NULL,
 'GET', '/api/admin-config/orders/reconciliation/export-tasks', NULL, 258, FALSE, 'ENABLED',
 '订单对账导出任务列表，当前返回空分页等待导出任务表落库', 'system', 'system'),
('API_ADMIN_ORDER_EXPORT_TASK_DOWNLOAD', NULL, 'API', '订单对账导出任务下载接口', NULL, NULL,
 'GET', '/api/admin-config/orders/reconciliation/export-tasks/**', NULL, 257, FALSE, 'ENABLED',
 '订单对账导出任务下载，当前返回业务错误等待文件存储落库', 'system', 'system'),
('API_ADMIN_TICKET_INSTANCE_READ', NULL, 'API', '票码实例列表接口', NULL, NULL,
 'GET', '/api/admin-config/ticket/instances', NULL, 256, FALSE, 'ENABLED',
 '票务中心票码实例列表，当前返回空分页等待票码生命周期表落库', 'system', 'system'),
('API_ADMIN_TICKET_INSTANCE_DETAIL', NULL, 'API', '票码实例详情接口', NULL, NULL,
 'GET', '/api/admin-config/ticket/instances/**', NULL, 255, FALSE, 'ENABLED',
 '票务中心票码实例详情，当前返回业务错误等待票码生命周期表落库', 'system', 'system'),
('API_ADMIN_TICKET_INSTANCE_VOID', NULL, 'API', '票码实例作废接口', NULL, NULL,
 'POST', '/api/admin-config/ticket/instances/**/void', NULL, 254, FALSE, 'ENABLED',
 '票务中心票码实例作废，当前返回业务错误等待票码生命周期表落库', 'system', 'system'),
('API_ADMIN_TICKET_INSTANCE_RESEND', NULL, 'API', '票码实例补发接口', NULL, NULL,
 'POST', '/api/admin-config/ticket/instances/**/resend', NULL, 253, FALSE, 'ENABLED',
 '票务中心票码实例补发，当前返回业务错误等待票码生命周期表落库', 'system', 'system')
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
VALUES
('SUPER_ADMIN', 'API_ADMIN_ORDER_RISK_READ'),
('SUPER_ADMIN', 'API_ADMIN_ORDER_RISK_UPDATE'),
('SUPER_ADMIN', 'API_ADMIN_ORDER_EXPORT_TASK_READ'),
('SUPER_ADMIN', 'API_ADMIN_ORDER_EXPORT_TASK_DOWNLOAD'),
('SUPER_ADMIN', 'API_ADMIN_TICKET_INSTANCE_READ'),
('SUPER_ADMIN', 'API_ADMIN_TICKET_INSTANCE_DETAIL'),
('SUPER_ADMIN', 'API_ADMIN_TICKET_INSTANCE_VOID'),
('SUPER_ADMIN', 'API_ADMIN_TICKET_INSTANCE_RESEND')
ON CONFLICT (role_code, permission_code) DO NOTHING;
