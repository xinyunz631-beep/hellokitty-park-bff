CREATE TABLE IF NOT EXISTS admin_order_aftersale (
    id BIGSERIAL PRIMARY KEY,
    record_id VARCHAR(96) NOT NULL UNIQUE,
    order_no VARCHAR(64) NOT NULL,
    business_type VARCHAR(32) NOT NULL,
    aftersale_type VARCHAR(32) NOT NULL DEFAULT 'refund',
    aftersale_status VARCHAR(32) NOT NULL DEFAULT 'pendingReview',
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_order_aftersale_business CHECK (business_type IN ('ticket', 'mall', 'hotel', 'dining')),
    CONSTRAINT ck_admin_order_aftersale_type CHECK (aftersale_type IN ('cancel', 'refund', 'return', 'exchange', 'complaint')),
    CONSTRAINT ck_admin_order_aftersale_status CHECK (aftersale_status IN ('pendingReview', 'processing', 'approved', 'rejected', 'completed'))
);

COMMENT ON TABLE admin_order_aftersale IS '后台订单中心售后审核扩展表';
COMMENT ON COLUMN admin_order_aftersale.payload IS '前端 AftersaleRecord 完整字段快照';

CREATE INDEX IF NOT EXISTS idx_admin_order_aftersale_order
    ON admin_order_aftersale (order_no, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_order_aftersale_status
    ON admin_order_aftersale (business_type, aftersale_type, aftersale_status, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_order_aftersale_payload
    ON admin_order_aftersale USING GIN (payload)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_order_logistics (
    id BIGSERIAL PRIMARY KEY,
    logistics_id VARCHAR(96) NOT NULL UNIQUE,
    order_no VARCHAR(64) NOT NULL,
    business_type VARCHAR(32) NOT NULL,
    tracking_number VARCHAR(128),
    logistics_status VARCHAR(32) NOT NULL DEFAULT 'pendingShipment',
    status_text VARCHAR(64) NOT NULL DEFAULT '待发货',
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_order_logistics_business CHECK (business_type IN ('ticket', 'mall', 'hotel', 'dining')),
    CONSTRAINT ck_admin_order_logistics_status CHECK (logistics_status IN ('pendingShipment', 'collected', 'inTransit', 'delivering', 'signed', 'exception'))
);

COMMENT ON TABLE admin_order_logistics IS '后台订单中心物流处理扩展表';
COMMENT ON COLUMN admin_order_logistics.payload IS '前端 OrderLogisticsRecord 完整字段快照';

CREATE INDEX IF NOT EXISTS idx_admin_order_logistics_order
    ON admin_order_logistics (order_no, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_order_logistics_status
    ON admin_order_logistics (business_type, logistics_status, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_order_logistics_payload
    ON admin_order_logistics USING GIN (payload)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_order_review (
    id BIGSERIAL PRIMARY KEY,
    review_id VARCHAR(96) NOT NULL UNIQUE,
    order_no VARCHAR(64) NOT NULL,
    item_id VARCHAR(128) NOT NULL,
    business_type VARCHAR(32) NOT NULL,
    review_status VARCHAR(32) NOT NULL DEFAULT 'pendingReview',
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_order_review_business CHECK (business_type IN ('ticket', 'mall', 'hotel', 'dining')),
    CONSTRAINT ck_admin_order_review_status CHECK (review_status IN ('pendingReview', 'visible', 'blocked'))
);

COMMENT ON TABLE admin_order_review IS '后台订单中心评价审核扩展表';
COMMENT ON COLUMN admin_order_review.payload IS '前端 OrderReviewRecord 完整字段快照';

CREATE INDEX IF NOT EXISTS idx_admin_order_review_order
    ON admin_order_review (order_no, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_order_review_status
    ON admin_order_review (business_type, review_status, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_order_review_payload
    ON admin_order_review USING GIN (payload)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_park_order_admin_created
    ON park_order (created_at DESC, id DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_park_order_admin_status
    ON park_order (scene_type, order_status, channel, created_at DESC)
    WHERE deleted = FALSE;

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('ORDER_CENTER', NULL, 'MENU', '订单中心', '/trade/order', 'order/index', NULL, NULL, 'shopping-bag', 830, TRUE, 'ENABLED', '跨业态订单、售后、物流和评价审核一级菜单', 'system', 'system'),
('ORDER_LIST', 'ORDER_CENTER', 'MENU', '订单列表', '/trade/order/list', 'order/index', NULL, NULL, 'list-ordered', 500, TRUE, 'ENABLED', '跨业态订单查询和详情页面', 'system', 'system'),
('ORDER_AFTERSALE', 'ORDER_CENTER', 'MENU', '退款售后', '/trade/order/refund', 'order/refund', NULL, NULL, 'undo-2', 480, TRUE, 'ENABLED', '退款售后审核页面', 'system', 'system'),
('ORDER_LOGISTICS', 'ORDER_CENTER', 'MENU', '物流处理', '/trade/order/logistics', 'order/logistics', NULL, NULL, 'truck', 460, TRUE, 'ENABLED', '商城物流处理页面', 'system', 'system'),
('ORDER_REVIEW', 'ORDER_CENTER', 'MENU', '评价审核', '/trade/order/reviews', 'order/reviews', NULL, NULL, 'message-square-check', 440, TRUE, 'ENABLED', '订单评价审核页面', 'system', 'system'),
('ORDER_AFTERSALE_AUDIT', 'ORDER_AFTERSALE', 'BUTTON', '售后审核', NULL, NULL, NULL, NULL, NULL, 420, TRUE, 'ENABLED', '审核退款、退货、换货和客诉申请', 'system', 'system'),
('ORDER_LOGISTICS_EDIT', 'ORDER_LOGISTICS', 'BUTTON', '物流处理', NULL, NULL, NULL, NULL, NULL, 410, TRUE, 'ENABLED', '维护物流公司、运单、状态和异常备注', 'system', 'system'),
('ORDER_REVIEW_AUDIT', 'ORDER_REVIEW', 'BUTTON', '评价审核', NULL, NULL, NULL, NULL, NULL, 400, TRUE, 'ENABLED', '展示或屏蔽订单评价', 'system', 'system'),
('API_ADMIN_ORDER_READ', 'ORDER_CENTER', 'API', '订单查询接口', NULL, NULL, 'GET', '/api/admin-config/orders/**', NULL, 390, FALSE, 'ENABLED', '订单列表、详情、售后、物流和评价查询接口', 'system', 'system'),
('API_ADMIN_ORDER_OPERATION', 'ORDER_CENTER', 'API', '订单运营接口', NULL, NULL, 'PATCH', '/api/admin-config/orders/**', NULL, 380, FALSE, 'ENABLED', '售后审核、物流处理和评价审核接口', 'system', 'system'),
('ANALYTICS', NULL, 'MENU', '数据分析', '/data', 'analytics/index', NULL, NULL, 'bar-chart-3', 810, TRUE, 'ENABLED', '实时分析、转化漏斗和会员洞察一级菜单', 'system', 'system'),
('ANALYTICS_REALTIME', 'ANALYTICS', 'MENU', '实时分析', '/data/realtime', 'analytics/index', NULL, NULL, 'activity', 300, TRUE, 'ENABLED', '交易履约实时指标页面', 'system', 'system'),
('ANALYTICS_FUNNEL', 'ANALYTICS', 'MENU', '转化漏斗', '/data/funnel', 'analytics/funnel', NULL, NULL, 'filter', 280, TRUE, 'ENABLED', '订单转化漏斗页面', 'system', 'system'),
('ANALYTICS_MEMBER', 'ANALYTICS', 'MENU', '会员洞察', '/data/member', 'analytics/member', NULL, NULL, 'users-round', 260, TRUE, 'ENABLED', '会员订单和权益洞察页面', 'system', 'system'),
('API_ADMIN_ANALYTICS_READ', 'ANALYTICS', 'API', '数据分析查询接口', NULL, NULL, 'GET', '/api/admin-config/analytics/**', NULL, 240, FALSE, 'ENABLED', '数据分析洞察列表接口', 'system', 'system')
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
    'ORDER_CENTER',
    'ORDER_LIST',
    'ORDER_AFTERSALE',
    'ORDER_LOGISTICS',
    'ORDER_REVIEW',
    'ORDER_AFTERSALE_AUDIT',
    'ORDER_LOGISTICS_EDIT',
    'ORDER_REVIEW_AUDIT',
    'API_ADMIN_ORDER_READ',
    'API_ADMIN_ORDER_OPERATION',
    'ANALYTICS',
    'ANALYTICS_REALTIME',
    'ANALYTICS_FUNNEL',
    'ANALYTICS_MEMBER',
    'API_ADMIN_ANALYTICS_READ'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
