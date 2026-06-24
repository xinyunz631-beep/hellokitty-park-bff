CREATE TABLE IF NOT EXISTS admin_mall_product (
    id BIGSERIAL PRIMARY KEY,
    spu_id VARCHAR(96) NOT NULL UNIQUE,
    product_code VARCHAR(96) NOT NULL UNIQUE,
    title VARCHAR(128) NOT NULL,
    subtitle VARCHAR(256),
    category_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    brand_name VARCHAR(128),
    character_name VARCHAR(128),
    merchant_id VARCHAR(96) NOT NULL,
    merchant_name VARCHAR(128) NOT NULL,
    product_type VARCHAR(32) NOT NULL DEFAULT 'normal',
    tags JSONB NOT NULL DEFAULT '[]'::jsonb,
    sales_text VARCHAR(256),
    min_price BIGINT NOT NULL DEFAULT 0,
    max_price BIGINT NOT NULL DEFAULT 0,
    market_min_price BIGINT,
    market_max_price BIGINT,
    sale_status VARCHAR(32) NOT NULL DEFAULT 'offSale',
    sale_start_at TIMESTAMPTZ,
    sale_end_at TIMESTAMPTZ,
    main_image_url VARCHAR(512) NOT NULL,
    gallery_images JSONB NOT NULL DEFAULT '[]'::jsonb,
    detail_images JSONB NOT NULL DEFAULT '[]'::jsonb,
    detail_html TEXT NOT NULL DEFAULT '',
    share_title VARCHAR(128),
    share_image_url VARCHAR(512),
    service_phone VARCHAR(64),
    param_groups JSONB NOT NULL DEFAULT '{}'::jsonb,
    limit_per_order INTEGER NOT NULL DEFAULT 1,
    limit_per_member INTEGER,
    can_refund BOOLEAN NOT NULL DEFAULT TRUE,
    can_after_sale BOOLEAN NOT NULL DEFAULT TRUE,
    after_sale_rule TEXT,
    coupon_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    promotion_text VARCHAR(256),
    recommend_product_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    spec_groups JSONB NOT NULL DEFAULT '[]'::jsonb,
    skus JSONB NOT NULL DEFAULT '[]'::jsonb,
    shipping_rule JSONB NOT NULL DEFAULT '{"shippingMode":"express","freightAmount":0,"supportedRegionKeywords":[],"unsupportedRegionKeywords":[]}'::jsonb,
    audit_records JSONB NOT NULL DEFAULT '[]'::jsonb,
    ticket_product_codes JSONB NOT NULL DEFAULT '[]'::jsonb,
    ticket_bundle_rules JSONB NOT NULL DEFAULT '[]'::jsonb,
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
    CONSTRAINT ck_admin_mall_product_type CHECK (product_type IN ('normal', 'exchange', 'gift', 'virtual')),
    CONSTRAINT ck_admin_mall_product_sale CHECK (sale_status IN ('onSale', 'offSale', 'soldOut', 'preSale')),
    CONSTRAINT ck_admin_mall_product_publish CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived'))
);

COMMENT ON TABLE admin_mall_product IS '后台商城 SPU 商品配置表';
COMMENT ON COLUMN admin_mall_product.ticket_product_codes IS '商城商品关联票务商品编码，供套票、加购票、赠票联动使用';
COMMENT ON COLUMN admin_mall_product.ticket_bundle_rules IS '商城商品票务联动规则 JSON';

CREATE INDEX IF NOT EXISTS idx_admin_mall_product_status
    ON admin_mall_product (publish_status, sale_status, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_mall_product_category
    ON admin_mall_product USING GIN (category_ids)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_mall_product_ticket
    ON admin_mall_product USING GIN (ticket_product_codes)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_mall_sku (
    id BIGSERIAL PRIMARY KEY,
    spu_id VARCHAR(96) NOT NULL,
    sku_id VARCHAR(128) NOT NULL,
    sku_code VARCHAR(128) NOT NULL,
    option_ids JSONB NOT NULL DEFAULT '{}'::jsonb,
    sku_text VARCHAR(256) NOT NULL,
    image_url VARCHAR(512),
    price BIGINT NOT NULL DEFAULT 0,
    market_price BIGINT,
    cost_price BIGINT,
    stock INTEGER NOT NULL DEFAULT 0,
    total_stock INTEGER NOT NULL DEFAULT 0,
    sold_stock INTEGER NOT NULL DEFAULT 0,
    locked_stock INTEGER NOT NULL DEFAULT 0,
    safety_stock INTEGER NOT NULL DEFAULT 0,
    barcode VARCHAR(128),
    weight INTEGER,
    volume_text VARCHAR(64),
    gift_text VARCHAR(128),
    limit_per_order INTEGER,
    pre_sale_ship_at TIMESTAMPTZ,
    warehouse_id VARCHAR(32) NOT NULL DEFAULT 'parkStore',
    channel VARCHAR(32) NOT NULL DEFAULT 'miniProgram',
    sale_status VARCHAR(32) NOT NULL DEFAULT 'offSale',
    operator_name VARCHAR(64),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_mall_sku UNIQUE (spu_id, sku_id),
    CONSTRAINT ck_admin_mall_sku_sale CHECK (sale_status IN ('onSale', 'offSale', 'soldOut', 'preSale')),
    CONSTRAINT ck_admin_mall_sku_warehouse CHECK (warehouse_id IN ('centralWarehouse', 'parkStore', 'hotelConcierge', 'pickupPoint'))
);

COMMENT ON TABLE admin_mall_sku IS '后台商城 SKU、价格和库存快照表';

CREATE INDEX IF NOT EXISTS idx_admin_mall_sku_spu
    ON admin_mall_sku (spu_id, sale_status, updated_at DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_mall_category (
    id BIGSERIAL PRIMARY KEY,
    category_id VARCHAR(96) NOT NULL UNIQUE,
    parent_id VARCHAR(96),
    title VARCHAR(128) NOT NULL,
    icon_url VARCHAR(512),
    banner_url VARCHAR(512),
    sort_order INTEGER NOT NULL DEFAULT 0,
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
    CONSTRAINT ck_admin_mall_category_publish CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived'))
);

COMMENT ON TABLE admin_mall_category IS '后台商城分类配置表';

CREATE INDEX IF NOT EXISTS idx_admin_mall_category_parent
    ON admin_mall_category (parent_id, sort_order DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_mall_recommendation (
    id BIGSERIAL PRIMARY KEY,
    pool_id VARCHAR(96) NOT NULL UNIQUE,
    title VARCHAR(128) NOT NULL,
    placement VARCHAR(64) NOT NULL,
    keyword VARCHAR(128),
    source_type VARCHAR(32) NOT NULL DEFAULT 'manual',
    linked_product_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    sort_order INTEGER NOT NULL DEFAULT 0,
    start_at TIMESTAMPTZ,
    end_at TIMESTAMPTZ,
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
    CONSTRAINT ck_admin_mall_recommend_source CHECK (source_type IN ('manual', 'search', 'coupon', 'category')),
    CONSTRAINT ck_admin_mall_recommend_publish CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived'))
);

COMMENT ON TABLE admin_mall_recommendation IS '后台商城推荐池和热搜词配置表';

CREATE INDEX IF NOT EXISTS idx_admin_mall_recommend_placement
    ON admin_mall_recommendation (placement, publish_status, sort_order DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_mall_gift_rule (
    id BIGSERIAL PRIMARY KEY,
    gift_rule_id VARCHAR(96) NOT NULL UNIQUE,
    title VARCHAR(128) NOT NULL,
    condition_type VARCHAR(32) NOT NULL,
    threshold_amount BIGINT,
    threshold_quantity INTEGER,
    applicable_product_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    gift_product_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    gift_quantity INTEGER NOT NULL DEFAULT 1,
    stock_limit INTEGER NOT NULL DEFAULT 0,
    start_at TIMESTAMPTZ,
    end_at TIMESTAMPTZ,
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
    CONSTRAINT ck_admin_mall_gift_condition CHECK (condition_type IN ('amount', 'quantity', 'product')),
    CONSTRAINT ck_admin_mall_gift_publish CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived'))
);

COMMENT ON TABLE admin_mall_gift_rule IS '后台商城赠品规则配置表';

CREATE INDEX IF NOT EXISTS idx_admin_mall_gift_status
    ON admin_mall_gift_rule (publish_status, updated_at DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_mall_inventory_record (
    id BIGSERIAL PRIMARY KEY,
    inventory_id VARCHAR(256) NOT NULL UNIQUE,
    spu_id VARCHAR(96) NOT NULL,
    sku_id VARCHAR(128) NOT NULL,
    warehouse_id VARCHAR(32) NOT NULL DEFAULT 'parkStore',
    channel VARCHAR(32) NOT NULL DEFAULT 'miniProgram',
    price BIGINT NOT NULL DEFAULT 0,
    stock INTEGER NOT NULL DEFAULT 0,
    total_stock INTEGER NOT NULL DEFAULT 0,
    sold_stock INTEGER NOT NULL DEFAULT 0,
    locked_stock INTEGER NOT NULL DEFAULT 0,
    safety_stock INTEGER NOT NULL DEFAULT 0,
    sale_status VARCHAR(32) NOT NULL DEFAULT 'offSale',
    shipping_mode VARCHAR(32) NOT NULL DEFAULT 'express',
    freight_amount BIGINT NOT NULL DEFAULT 0,
    free_shipping_threshold BIGINT,
    pickup_store_id VARCHAR(96),
    supported_region_keywords JSONB NOT NULL DEFAULT '[]'::jsonb,
    unsupported_region_keywords JSONB NOT NULL DEFAULT '[]'::jsonb,
    reason_text VARCHAR(256),
    operator_name VARCHAR(64),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_mall_inventory_sale CHECK (sale_status IN ('onSale', 'offSale', 'soldOut', 'preSale')),
    CONSTRAINT ck_admin_mall_inventory_shipping CHECK (shipping_mode IN ('express', 'pickup', 'none')),
    CONSTRAINT ck_admin_mall_inventory_warehouse CHECK (warehouse_id IN ('centralWarehouse', 'parkStore', 'hotelConcierge', 'pickupPoint'))
);

COMMENT ON TABLE admin_mall_inventory_record IS '后台商城 SKU 库存和配送配置表';

CREATE INDEX IF NOT EXISTS idx_admin_mall_inventory_sku
    ON admin_mall_inventory_record (spu_id, sku_id, warehouse_id, channel)
    WHERE deleted = FALSE;

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('MALL', NULL, 'MENU', '商城中心', '/trade/mall', 'mall/index', NULL, NULL, 'shopping-bag', 750, TRUE, 'ENABLED', '商城商品、分类、推荐、赠品、库存和票务联动一级菜单', 'system', 'system'),
('MALL_PRODUCT', 'MALL', 'MENU', '商城商品', '/trade/mall/products', 'mall/products', NULL, NULL, 'package', 500, TRUE, 'ENABLED', '商城 SPU、SKU、规格、媒体和票务联动配置页面', 'system', 'system'),
('MALL_CATEGORY', 'MALL', 'MENU', '商城分类', '/trade/mall/categories', 'mall/categories', NULL, NULL, 'folder-tree', 400, TRUE, 'ENABLED', '商城分类树和筛选配置页面', 'system', 'system'),
('MALL_RECOMMENDATION', 'MALL', 'MENU', '搜索推荐', '/trade/mall/recommendations', 'mall/recommendations', NULL, NULL, 'sparkles', 300, TRUE, 'ENABLED', '商城推荐池和热搜词配置页面', 'system', 'system'),
('MALL_GIFT', 'MALL', 'MENU', '赠品规则', '/trade/mall/gifts', 'mall/gifts', NULL, NULL, 'gift', 200, TRUE, 'ENABLED', '商城满额赠、满件赠和指定商品赠规则页面', 'system', 'system'),
('MALL_INVENTORY', 'MALL', 'MENU', '库存配送', '/trade/mall/inventory', 'mall/inventory', NULL, NULL, 'warehouse', 100, TRUE, 'ENABLED', '商城 SKU 库存、仓点、渠道和配送配置页面', 'system', 'system'),
('MALL_PRODUCT_CREATE', 'MALL_PRODUCT', 'BUTTON', '新增商城商品', NULL, NULL, NULL, NULL, NULL, 500, TRUE, 'ENABLED', '商城商品新增按钮', 'system', 'system'),
('MALL_PRODUCT_EDIT', 'MALL_PRODUCT', 'BUTTON', '编辑商城商品', NULL, NULL, NULL, NULL, NULL, 490, TRUE, 'ENABLED', '商城商品编辑按钮', 'system', 'system'),
('MALL_PRODUCT_STATUS', 'MALL_PRODUCT', 'BUTTON', '变更商品状态', NULL, NULL, NULL, NULL, NULL, 480, TRUE, 'ENABLED', '商城商品提交审核、发布、下线、归档和售卖状态按钮', 'system', 'system'),
('MALL_CATEGORY_EDIT', 'MALL_CATEGORY', 'BUTTON', '编辑商城分类', NULL, NULL, NULL, NULL, NULL, 400, TRUE, 'ENABLED', '商城分类新增编辑按钮', 'system', 'system'),
('MALL_RECOMMENDATION_EDIT', 'MALL_RECOMMENDATION', 'BUTTON', '编辑搜索推荐', NULL, NULL, NULL, NULL, NULL, 300, TRUE, 'ENABLED', '商城推荐池和热搜词新增编辑按钮', 'system', 'system'),
('MALL_GIFT_EDIT', 'MALL_GIFT', 'BUTTON', '编辑赠品规则', NULL, NULL, NULL, NULL, NULL, 200, TRUE, 'ENABLED', '商城赠品规则新增编辑按钮', 'system', 'system'),
('MALL_INVENTORY_EDIT', 'MALL_INVENTORY', 'BUTTON', '编辑库存配送', NULL, NULL, NULL, NULL, NULL, 100, TRUE, 'ENABLED', '商城 SKU 库存和配送编辑按钮', 'system', 'system'),
('API_ADMIN_MALL_READ', 'MALL', 'API', '商城查询接口', NULL, NULL, 'GET', '/api/admin-config/mall/**', NULL, 360, FALSE, 'ENABLED', '商城商品、分类、推荐、赠品、库存和票务选择查询接口', 'system', 'system'),
('API_ADMIN_MALL_CREATE', 'MALL', 'API', '商城新增接口', NULL, NULL, 'POST', '/api/admin-config/mall/**', NULL, 350, FALSE, 'ENABLED', '商城商品、分类、推荐和赠品新增接口', 'system', 'system'),
('API_ADMIN_MALL_UPDATE', 'MALL', 'API', '商城编辑接口', NULL, NULL, 'PUT', '/api/admin-config/mall/**', NULL, 340, FALSE, 'ENABLED', '商城商品、分类、推荐、赠品和库存编辑接口', 'system', 'system'),
('API_ADMIN_MALL_STATUS', 'MALL_PRODUCT', 'API', '商城状态接口', NULL, NULL, 'PATCH', '/api/admin-config/mall/products/**', NULL, 330, FALSE, 'ENABLED', '商城商品发布和售卖状态接口', 'system', 'system')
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
    'MALL',
    'MALL_PRODUCT',
    'MALL_CATEGORY',
    'MALL_RECOMMENDATION',
    'MALL_GIFT',
    'MALL_INVENTORY',
    'MALL_PRODUCT_CREATE',
    'MALL_PRODUCT_EDIT',
    'MALL_PRODUCT_STATUS',
    'MALL_CATEGORY_EDIT',
    'MALL_RECOMMENDATION_EDIT',
    'MALL_GIFT_EDIT',
    'MALL_INVENTORY_EDIT',
    'API_ADMIN_MALL_READ',
    'API_ADMIN_MALL_CREATE',
    'API_ADMIN_MALL_UPDATE',
    'API_ADMIN_MALL_STATUS'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
