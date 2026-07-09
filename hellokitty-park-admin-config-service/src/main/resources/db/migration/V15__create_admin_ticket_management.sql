CREATE TABLE IF NOT EXISTS admin_ticket_product (
    id BIGSERIAL PRIMARY KEY,
    product_code VARCHAR(96) NOT NULL UNIQUE,
    title VARCHAR(128) NOT NULL,
    subtitle VARCHAR(256),
    product_type VARCHAR(32) NOT NULL DEFAULT 'singleDay',
    category_section VARCHAR(32) NOT NULL DEFAULT 'ticket',
    admission_mode VARCHAR(32) NOT NULL DEFAULT 'dateOnly',
    capacity_mode VARCHAR(32) NOT NULL DEFAULT 'limited',
    cover_images JSONB NOT NULL DEFAULT '[]'::jsonb,
    tags JSONB NOT NULL DEFAULT '[]'::jsonb,
    badge_text VARCHAR(64),
    min_price BIGINT NOT NULL DEFAULT 0,
    max_price BIGINT NOT NULL DEFAULT 0,
    stock_mode VARCHAR(32) NOT NULL DEFAULT 'daily',
    sale_start_at TIMESTAMPTZ,
    sale_end_at TIMESTAMPTZ,
    visit_start_at DATE,
    visit_end_at DATE,
    blackout_dates JSONB NOT NULL DEFAULT '[]'::jsonb,
    entry_address VARCHAR(128),
    service_phone VARCHAR(64),
    notice TEXT,
    refund_rule TEXT,
    offline_sale_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    offline_issue_mode VARCHAR(32),
    pos_terminal_scope JSONB NOT NULL DEFAULT '[]'::jsonb,
    gate_device_scope JSONB NOT NULL DEFAULT '[]'::jsonb,
    verification_channels JSONB NOT NULL DEFAULT '[]'::jsonb,
    id_card_verification_required BOOLEAN NOT NULL DEFAULT TRUE,
    member_code_verification_required BOOLEAN NOT NULL DEFAULT FALSE,
    manual_fallback_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    addons JSONB NOT NULL DEFAULT '[]'::jsonb,
    audit_records JSONB NOT NULL DEFAULT '[]'::jsonb,
    sku_rules JSONB NOT NULL DEFAULT '[]'::jsonb,
    publish_status VARCHAR(32) NOT NULL DEFAULT 'draft',
    channels JSONB NOT NULL DEFAULT '["miniProgram"]'::jsonb,
    effective_at TIMESTAMPTZ,
    expired_at TIMESTAMPTZ,
    operator_name VARCHAR(64),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_ticket_product_type CHECK (product_type IN ('singleDay', 'annualPass', 'combo', 'night', 'channel')),
    CONSTRAINT ck_admin_ticket_product_stock CHECK (stock_mode IN ('daily', 'shared')),
    CONSTRAINT ck_admin_ticket_product_publish CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived'))
);

COMMENT ON TABLE admin_ticket_product IS '后台票务商品配置表';
COMMENT ON COLUMN admin_ticket_product.product_code IS '票务商品编码，全局唯一';
COMMENT ON COLUMN admin_ticket_product.sku_rules IS '票种、实名字段、资格和核验规则 JSON';
COMMENT ON COLUMN admin_ticket_product.audit_records IS '票务商品操作审计记录 JSON';

CREATE INDEX IF NOT EXISTS idx_admin_ticket_product_status_type
    ON admin_ticket_product (publish_status, product_type, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_ticket_product_channels
    ON admin_ticket_product USING GIN (channels)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_ticket_inventory_day (
    id BIGSERIAL PRIMARY KEY,
    inventory_no VARCHAR(256) NOT NULL UNIQUE,
    product_code VARCHAR(96) NOT NULL,
    sku_id VARCHAR(128) NOT NULL,
    inventory_date DATE NOT NULL,
    time_slot VARCHAR(64),
    price BIGINT NOT NULL DEFAULT 0,
    total_stock INTEGER NOT NULL DEFAULT 0,
    sold_stock INTEGER NOT NULL DEFAULT 0,
    locked_stock INTEGER NOT NULL DEFAULT 0,
    safety_stock INTEGER NOT NULL DEFAULT 0,
    publish_status VARCHAR(32) NOT NULL DEFAULT 'draft',
    sale_status VARCHAR(32) NOT NULL DEFAULT 'closed',
    restriction_reason VARCHAR(256),
    operator_name VARCHAR(64),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_ticket_inventory_publish CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived')),
    CONSTRAINT ck_admin_ticket_inventory_sale CHECK (sale_status IN ('onSale', 'soldOut', 'closed', 'restricted'))
);

COMMENT ON TABLE admin_ticket_inventory_day IS '后台票务单日库存和价格配置表';
COMMENT ON COLUMN admin_ticket_inventory_day.inventory_no IS '库存日历编号，前端编辑使用';
COMMENT ON COLUMN admin_ticket_inventory_day.product_code IS '票务商品编码';
COMMENT ON COLUMN admin_ticket_inventory_day.sku_id IS '票种 ID';

CREATE INDEX IF NOT EXISTS idx_admin_ticket_inventory_product_date
    ON admin_ticket_inventory_day (product_code, sku_id, inventory_date)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_ticket_inventory_status
    ON admin_ticket_inventory_day (publish_status, sale_status, inventory_date)
    WHERE deleted = FALSE;

DO $$
BEGIN
    IF to_regclass('public.menu_purchase_item') IS NOT NULL THEN
        INSERT INTO admin_ticket_product (
            product_code,
            title,
            subtitle,
            product_type,
            category_section,
            admission_mode,
            capacity_mode,
            cover_images,
            tags,
            badge_text,
            min_price,
            max_price,
            stock_mode,
            sale_start_at,
            sale_end_at,
            visit_start_at,
            visit_end_at,
            blackout_dates,
            entry_address,
            service_phone,
            notice,
            refund_rule,
            offline_sale_enabled,
            offline_issue_mode,
            pos_terminal_scope,
            gate_device_scope,
            verification_channels,
            id_card_verification_required,
            member_code_verification_required,
            manual_fallback_enabled,
            addons,
            audit_records,
            sku_rules,
            publish_status,
            channels,
            effective_at,
            expired_at,
            operator_name,
            created_by,
            updated_by
        )
        SELECT menu_no,
               menu_name,
               subtitle,
               CASE
                   WHEN menu_name LIKE '%年卡%' THEN 'annualPass'
                   WHEN menu_name LIKE '%套票%' THEN 'combo'
                   WHEN menu_name LIKE '%夜%' THEN 'night'
                   ELSE 'singleDay'
               END,
               CASE
                   WHEN menu_name LIKE '%年卡%' THEN 'annualPass'
                   WHEN menu_name LIKE '%亲子%' THEN 'parentChild'
                   WHEN menu_name LIKE '%套票%' THEN 'combo'
                   WHEN menu_name LIKE '%夜%' THEN 'limitedOffer'
                   ELSE 'ticket'
               END,
               CASE
                   WHEN menu_name LIKE '%夜%' THEN 'timeSlot'
                   WHEN menu_name LIKE '%年卡%' THEN 'openDate'
                   ELSE 'dateOnly'
               END,
               CASE
                   WHEN menu_name LIKE '%年卡%' THEN 'sharedPool'
                   WHEN menu_name LIKE '%夜%' THEN 'perSlot'
                   ELSE 'limited'
               END,
               CASE
                   WHEN image_url IS NULL THEN '[]'::jsonb
                   ELSE jsonb_build_array(jsonb_build_object('id', menu_no || '_cover', 'url', image_url, 'alt', menu_name, 'sortOrder', 1))
               END,
               CASE
                   WHEN badge_text IS NULL THEN '[]'::jsonb
                   ELSE jsonb_build_array(badge_text)
               END,
               badge_text,
               COALESCE(price_cent, 0),
               GREATEST(COALESCE(price_cent, 0), COALESCE(original_price_cent, price_cent, 0)),
               'daily',
               start_at,
               end_at,
               start_at::date,
               end_at::date,
               '[]'::jsonb,
               '乐园主入口',
               '400-668-2026',
               COALESCE(description, subtitle, '<p>按购票规则购买和入园。</p>'),
               COALESCE(description, '<p>按乐园票务退改规则处理。</p>'),
               TRUE,
               CASE WHEN menu_name LIKE '%年卡%' THEN 'memberCodePickup' ELSE 'onlineExchange' END,
               '["南门售票窗口"]'::jsonb,
               '["南门闸机"]'::jsonb,
               CASE WHEN menu_name LIKE '%年卡%' THEN '["memberCode","idCard","manual"]'::jsonb ELSE '["ticketCode","idCard","scanner","manual"]'::jsonb END,
               TRUE,
               menu_name LIKE '%年卡%',
               TRUE,
               '[]'::jsonb,
               jsonb_build_array(jsonb_build_object(
                   'id', menu_no || '_sync',
                   'action', '同步配置',
                   'operator', COALESCE(updated_by, created_by, 'system'),
                   'operatedAt', to_char(COALESCE(updated_at, CURRENT_TIMESTAMP), 'YYYY-MM-DD HH24:MI'),
                   'remark', '同步购票菜单配置'
               )),
               jsonb_build_array(jsonb_build_object(
                   'id', menu_no || '_standard',
                   'productId', menu_no,
                   'variantCode', menu_no || '_standard',
                   'name', CASE WHEN menu_name LIKE '%年卡%' THEN '权益票' ELSE '标准票' END,
                   'audience', COALESCE(subtitle, '普通游客'),
                   'basePrice', COALESCE(price_cent, 0),
                   'marketPrice', COALESCE(original_price_cent, price_cent, 0),
                   'minQuantity', 1,
                   'maxQuantity', 4,
                   'travelerSlotMode', CASE WHEN menu_name LIKE '%年卡%' THEN 'annualAdultHolder' WHEN menu_name LIKE '%亲子%' THEN 'adultChildPair' ELSE 'singleTraveler' END,
                   'travelerRoles', CASE WHEN menu_name LIKE '%年卡%' THEN '["annualAdult"]'::jsonb WHEN menu_name LIKE '%亲子%' THEN '["adult","child"]'::jsonb ELSE '["adult"]'::jsonb END,
                   'requiredFields', CASE WHEN menu_name LIKE '%年卡%' THEN '["holderName","holderPhone","travelerIdCard"]'::jsonb ELSE '["travelerName","travelerPhone","travelerIdCard"]'::jsonb END,
                   'mobileRequired', TRUE,
                   'certificateRequired', TRUE,
                   'qualificationRule', CASE WHEN holiday_available = FALSE THEN '按售卖日历限制节假日可用性' ELSE '节假日可用' END,
                   'verificationMethod', CASE WHEN menu_name LIKE '%年卡%' THEN 'memberCode' ELSE 'idCard' END,
                   'offlineIdentityRequired', TRUE,
                   'refundRule', COALESCE(description, '按乐园票务退改规则处理')
               )),
               CASE WHEN status = 'ENABLED' THEN 'published' ELSE 'offline' END,
               '["miniProgram"]'::jsonb,
               start_at,
               end_at,
               COALESCE(updated_by, created_by, 'system'),
               COALESCE(created_by, 'system'),
               COALESCE(updated_by, created_by, 'system')
          FROM menu_purchase_item
         WHERE scene_type = 'TICKET'
           AND deleted = FALSE
        ON CONFLICT (product_code) DO NOTHING;
    END IF;
END $$;

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('TICKET', NULL, 'MENU', '票务中心', '/trade/ticket', 'ticket/index', NULL, NULL, 'ticket', 760, TRUE, 'ENABLED', '票务商品、库存、规则和审核一级菜单', 'system', 'system'),
('TICKET_PRODUCT', 'TICKET', 'MENU', '票务商品', '/trade/ticket/products', 'ticket/products', NULL, NULL, 'ticket', 400, TRUE, 'ENABLED', '票务商品列表和编辑页面', 'system', 'system'),
('TICKET_INVENTORY', 'TICKET', 'MENU', '库存日历', '/trade/ticket/inventory', 'ticket/inventory', NULL, NULL, 'calendar-days', 300, TRUE, 'ENABLED', '票务库存和价格日历页面', 'system', 'system'),
('TICKET_RULE', 'TICKET', 'MENU', '票种规则', '/trade/ticket/rules', 'ticket/rules', NULL, NULL, 'list-checks', 200, TRUE, 'ENABLED', '票种实名规则治理页面', 'system', 'system'),
('TICKET_AUDIT', 'TICKET', 'MENU', '发布审核', '/trade/ticket/audit', 'ticket/audit', NULL, NULL, 'check-circle', 100, TRUE, 'ENABLED', '票务发布审核页面', 'system', 'system'),
('TICKET_PRODUCT_CREATE', 'TICKET_PRODUCT', 'BUTTON', '新增票务商品', NULL, NULL, NULL, NULL, NULL, 400, TRUE, 'ENABLED', '票务商品新增按钮', 'system', 'system'),
('TICKET_PRODUCT_EDIT', 'TICKET_PRODUCT', 'BUTTON', '编辑票务商品', NULL, NULL, NULL, NULL, NULL, 390, TRUE, 'ENABLED', '票务商品编辑按钮', 'system', 'system'),
('TICKET_PRODUCT_STATUS', 'TICKET_PRODUCT', 'BUTTON', '变更发布状态', NULL, NULL, NULL, NULL, NULL, 380, TRUE, 'ENABLED', '票务商品提交审核、审核通过、下线和归档按钮', 'system', 'system'),
('TICKET_INVENTORY_EDIT', 'TICKET_INVENTORY', 'BUTTON', '编辑库存日历', NULL, NULL, NULL, NULL, NULL, 300, TRUE, 'ENABLED', '票务库存和价格编辑按钮', 'system', 'system'),
('API_ADMIN_TICKET_READ', 'TICKET', 'API', '票务查询接口', NULL, NULL, 'GET', '/api/admin-config/ticket/**', NULL, 260, FALSE, 'ENABLED', '票务商品、规则、审核和库存查询接口', 'system', 'system'),
('API_ADMIN_TICKET_PRODUCT_CREATE', 'TICKET_PRODUCT', 'API', '票务商品新增接口', NULL, NULL, 'POST', '/api/admin-config/ticket/products/**', NULL, 250, FALSE, 'ENABLED', '票务商品新增接口', 'system', 'system'),
('API_ADMIN_TICKET_PRODUCT_UPDATE', 'TICKET_PRODUCT', 'API', '票务商品编辑接口', NULL, NULL, 'PUT', '/api/admin-config/ticket/products/**', NULL, 240, FALSE, 'ENABLED', '票务商品编辑接口', 'system', 'system'),
('API_ADMIN_TICKET_PRODUCT_STATUS', 'TICKET_PRODUCT', 'API', '票务商品状态接口', NULL, NULL, 'PATCH', '/api/admin-config/ticket/products/**', NULL, 230, FALSE, 'ENABLED', '票务商品提交审核、审核通过、下线和归档接口', 'system', 'system'),
('API_ADMIN_TICKET_INVENTORY_UPDATE', 'TICKET_INVENTORY', 'API', '票务库存编辑接口', NULL, NULL, 'PUT', '/api/admin-config/ticket/inventory/**', NULL, 220, FALSE, 'ENABLED', '票务单日库存和价格编辑接口', 'system', 'system')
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
    'TICKET',
    'TICKET_PRODUCT',
    'TICKET_INVENTORY',
    'TICKET_RULE',
    'TICKET_AUDIT',
    'TICKET_PRODUCT_CREATE',
    'TICKET_PRODUCT_EDIT',
    'TICKET_PRODUCT_STATUS',
    'TICKET_INVENTORY_EDIT',
    'API_ADMIN_TICKET_READ',
    'API_ADMIN_TICKET_PRODUCT_CREATE',
    'API_ADMIN_TICKET_PRODUCT_UPDATE',
    'API_ADMIN_TICKET_PRODUCT_STATUS',
    'API_ADMIN_TICKET_INVENTORY_UPDATE'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
