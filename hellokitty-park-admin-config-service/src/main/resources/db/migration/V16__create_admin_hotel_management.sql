CREATE TABLE IF NOT EXISTS admin_hotel_profile (
    id BIGSERIAL PRIMARY KEY,
    hotel_id VARCHAR(96) NOT NULL UNIQUE,
    hotel_name VARCHAR(128) NOT NULL,
    label VARCHAR(64),
    hero_title VARCHAR(128) NOT NULL,
    hero_subtitle VARCHAR(256),
    address VARCHAR(256) NOT NULL,
    area_text VARCHAR(128),
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    location_name VARCHAR(128),
    location_address VARCHAR(256),
    intro_text TEXT NOT NULL,
    intro_rich_text TEXT,
    phone_number VARCHAR(64),
    gallery_images JSONB NOT NULL DEFAULT '[]'::jsonb,
    check_in_time_text VARCHAR(64) NOT NULL DEFAULT '15:00 后',
    check_out_time_text VARCHAR(64) NOT NULL DEFAULT '次日 12:00 前',
    booking_window_days INTEGER NOT NULL DEFAULT 90,
    max_nights INTEGER NOT NULL DEFAULT 7,
    max_rooms INTEGER NOT NULL DEFAULT 3,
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
    CONSTRAINT ck_admin_hotel_profile_publish CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived'))
);

COMMENT ON TABLE admin_hotel_profile IS '后台酒店资料配置表';
COMMENT ON COLUMN admin_hotel_profile.hotel_id IS '酒店资料编码，前端详情和房态关联使用';
COMMENT ON COLUMN admin_hotel_profile.gallery_images IS '酒店图集 JSON';

CREATE INDEX IF NOT EXISTS idx_admin_hotel_profile_status
    ON admin_hotel_profile (publish_status, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_hotel_profile_channels
    ON admin_hotel_profile USING GIN (channels)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_hotel_room_type (
    id BIGSERIAL PRIMARY KEY,
    room_type_id VARCHAR(96) NOT NULL UNIQUE,
    hotel_id VARCHAR(96) NOT NULL,
    kind VARCHAR(32) NOT NULL DEFAULT 'room',
    inventory_type VARCHAR(32) NOT NULL DEFAULT 'physical',
    title_template VARCHAR(128) NOT NULL,
    subtitle_template VARCHAR(256),
    image_url VARCHAR(512),
    gallery_images JSONB NOT NULL DEFAULT '[]'::jsonb,
    floor_text VARCHAR(64),
    area_text VARCHAR(64),
    bed_text VARCHAR(128),
    breakfast_text VARCHAR(128),
    base_adult_count INTEGER,
    base_child_count INTEGER,
    max_adult_count INTEGER,
    max_child_count INTEGER,
    capacity_text VARCHAR(128),
    include_text TEXT,
    facility_tags JSONB NOT NULL DEFAULT '[]'::jsonb,
    filter_keys JSONB NOT NULL DEFAULT '[]'::jsonb,
    sort_order INTEGER NOT NULL DEFAULT 0,
    audit_records JSONB NOT NULL DEFAULT '[]'::jsonb,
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
    CONSTRAINT ck_admin_hotel_room_kind CHECK (kind IN ('room', 'package')),
    CONSTRAINT ck_admin_hotel_room_inventory_type CHECK (inventory_type IN ('physical', 'virtual', 'pseudo')),
    CONSTRAINT ck_admin_hotel_room_publish CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived'))
);

COMMENT ON TABLE admin_hotel_room_type IS '后台酒店房型和套餐配置表';
COMMENT ON COLUMN admin_hotel_room_type.room_type_id IS '房型或套餐编码';
COMMENT ON COLUMN admin_hotel_room_type.audit_records IS '酒店房型操作审计记录 JSON';

CREATE INDEX IF NOT EXISTS idx_admin_hotel_room_hotel_status
    ON admin_hotel_room_type (hotel_id, publish_status, sort_order, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_hotel_room_filters
    ON admin_hotel_room_type USING GIN (filter_keys)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_hotel_rate_plan (
    id BIGSERIAL PRIMARY KEY,
    rate_plan_id VARCHAR(96) NOT NULL,
    room_type_id VARCHAR(96) NOT NULL,
    title VARCHAR(128) NOT NULL,
    rate_plan_type VARCHAR(32) NOT NULL DEFAULT 'standard',
    pricing_mode VARCHAR(32) NOT NULL DEFAULT 'perRoomNight',
    breakfast_text VARCHAR(128),
    bed_text VARCHAR(128),
    cancel_rule TEXT,
    cancel_policy_type VARCHAR(32) NOT NULL DEFAULT 'freeBeforeDeadline',
    policy_text TEXT,
    policy_html TEXT,
    base_price BIGINT NOT NULL DEFAULT 0,
    market_price BIGINT,
    base_stock INTEGER NOT NULL DEFAULT 0,
    included_ticket_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    included_ticket_rule TEXT,
    included_meal_rule TEXT,
    benefit_items JSONB NOT NULL DEFAULT '[]'::jsonb,
    applicable_date_range VARCHAR(128),
    booking_lead_time_hours INTEGER,
    min_los INTEGER,
    max_los INTEGER,
    filter_keys JSONB NOT NULL DEFAULT '[]'::jsonb,
    channels JSONB NOT NULL DEFAULT '["miniProgram"]'::jsonb,
    status VARCHAR(32) NOT NULL DEFAULT 'offSale',
    sort_order INTEGER NOT NULL DEFAULT 0,
    operator_name VARCHAR(64),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_hotel_rate_plan UNIQUE (room_type_id, rate_plan_id),
    CONSTRAINT ck_admin_hotel_rate_type CHECK (rate_plan_type IN ('standard', 'package', 'member', 'promotion')),
    CONSTRAINT ck_admin_hotel_pricing_mode CHECK (pricing_mode IN ('perRoomNight', 'perPerson', 'package')),
    CONSTRAINT ck_admin_hotel_cancel_policy CHECK (cancel_policy_type IN ('freeBeforeDeadline', 'nonRefundable', 'tiered')),
    CONSTRAINT ck_admin_hotel_rate_status CHECK (status IN ('onSale', 'offSale', 'soldOut', 'notStarted', 'restricted'))
);

COMMENT ON TABLE admin_hotel_rate_plan IS '后台酒店价规配置表';
COMMENT ON COLUMN admin_hotel_rate_plan.rate_plan_id IS '价规编码，房态库存和订单快照引用';

CREATE INDEX IF NOT EXISTS idx_admin_hotel_rate_room_status
    ON admin_hotel_rate_plan (room_type_id, status, sort_order)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_hotel_rate_channels
    ON admin_hotel_rate_plan USING GIN (channels)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_hotel_inventory_day (
    id BIGSERIAL PRIMARY KEY,
    inventory_no VARCHAR(320) NOT NULL UNIQUE,
    hotel_id VARCHAR(96) NOT NULL,
    room_type_id VARCHAR(96) NOT NULL,
    rate_plan_id VARCHAR(96) NOT NULL,
    inventory_date DATE NOT NULL,
    price BIGINT NOT NULL DEFAULT 0,
    market_price BIGINT,
    total_stock INTEGER NOT NULL DEFAULT 0,
    sold_stock INTEGER NOT NULL DEFAULT 0,
    locked_stock INTEGER NOT NULL DEFAULT 0,
    safety_stock INTEGER NOT NULL DEFAULT 0,
    sale_status VARCHAR(32) NOT NULL DEFAULT 'offSale',
    stop_sell BOOLEAN NOT NULL DEFAULT FALSE,
    closed_to_arrival BOOLEAN NOT NULL DEFAULT FALSE,
    closed_to_departure BOOLEAN NOT NULL DEFAULT FALSE,
    min_los INTEGER,
    max_los INTEGER,
    restriction_reason VARCHAR(256),
    operator_name VARCHAR(64),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_hotel_inventory_sale CHECK (sale_status IN ('onSale', 'offSale', 'soldOut', 'notStarted', 'restricted'))
);

COMMENT ON TABLE admin_hotel_inventory_day IS '后台酒店单日房态和价格配置表';
COMMENT ON COLUMN admin_hotel_inventory_day.inventory_no IS '房态库存编号，格式 hotelId~roomTypeId~ratePlanId~date';

CREATE INDEX IF NOT EXISTS idx_admin_hotel_inventory_room_date
    ON admin_hotel_inventory_day (hotel_id, room_type_id, rate_plan_id, inventory_date)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_hotel_inventory_status
    ON admin_hotel_inventory_day (sale_status, inventory_date)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_hotel_booking_rule (
    id BIGSERIAL PRIMARY KEY,
    rule_id VARCHAR(96) NOT NULL UNIQUE,
    max_rooms INTEGER NOT NULL DEFAULT 3,
    max_nights INTEGER NOT NULL DEFAULT 7,
    max_adults_per_room INTEGER NOT NULL DEFAULT 2,
    max_children_per_room INTEGER NOT NULL DEFAULT 2,
    child_age_range VARCHAR(64),
    child_age_min INTEGER,
    child_age_max INTEGER,
    guest_name_required BOOLEAN NOT NULL DEFAULT TRUE,
    guest_certificate_required BOOLEAN NOT NULL DEFAULT FALSE,
    contact_mobile_required BOOLEAN NOT NULL DEFAULT TRUE,
    invoice_text TEXT,
    cancel_policy_type VARCHAR(32) NOT NULL DEFAULT 'freeBeforeDeadline',
    cancel_deadline_hours INTEGER,
    cancel_rule TEXT,
    front_desk_sale_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    pos_terminal_scope JSONB NOT NULL DEFAULT '[]'::jsonb,
    verification_methods JSONB NOT NULL DEFAULT '[]'::jsonb,
    member_code_verification_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    id_card_verification_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    manual_fallback_enabled BOOLEAN NOT NULL DEFAULT TRUE,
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
    CONSTRAINT ck_admin_hotel_rule_cancel_policy CHECK (cancel_policy_type IN ('freeBeforeDeadline', 'nonRefundable', 'tiered')),
    CONSTRAINT ck_admin_hotel_rule_publish CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived'))
);

COMMENT ON TABLE admin_hotel_booking_rule IS '后台酒店入住和取消规则配置表';

CREATE INDEX IF NOT EXISTS idx_admin_hotel_rule_status
    ON admin_hotel_booking_rule (publish_status, updated_at DESC)
    WHERE deleted = FALSE;

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('HOTEL', NULL, 'MENU', '酒店中心', '/trade/hotel', 'hotel/index', NULL, NULL, 'hotel', 740, TRUE, 'ENABLED', '酒店资料、房型价规、房态和入住规则一级菜单', 'system', 'system'),
('HOTEL_PROFILE', 'HOTEL', 'MENU', '酒店资料', '/trade/hotel/profile', 'hotel/profile', NULL, NULL, 'building', 400, TRUE, 'ENABLED', '酒店资料列表和详情页面', 'system', 'system'),
('HOTEL_ROOM', 'HOTEL', 'MENU', '房型套餐', '/trade/hotel/rooms', 'hotel/rooms', NULL, NULL, 'bed', 300, TRUE, 'ENABLED', '酒店房型、套餐和价规页面', 'system', 'system'),
('HOTEL_INVENTORY', 'HOTEL', 'MENU', '房态库存', '/trade/hotel/inventory', 'hotel/inventory', NULL, NULL, 'calendar-days', 200, TRUE, 'ENABLED', '酒店价格、库存、满房和停售日历页面', 'system', 'system'),
('HOTEL_RULE', 'HOTEL', 'MENU', '入住规则', '/trade/hotel/rules', 'hotel/rules', NULL, NULL, 'list-checks', 100, TRUE, 'ENABLED', '酒店入住人数、发票、取消和核验规则页面', 'system', 'system'),
('HOTEL_PROFILE_CREATE', 'HOTEL_PROFILE', 'BUTTON', '新增酒店资料', NULL, NULL, NULL, NULL, NULL, 400, TRUE, 'ENABLED', '酒店资料新增按钮', 'system', 'system'),
('HOTEL_PROFILE_EDIT', 'HOTEL_PROFILE', 'BUTTON', '编辑酒店资料', NULL, NULL, NULL, NULL, NULL, 390, TRUE, 'ENABLED', '酒店资料编辑按钮', 'system', 'system'),
('HOTEL_PROFILE_STATUS', 'HOTEL_PROFILE', 'BUTTON', '变更酒店资料状态', NULL, NULL, NULL, NULL, NULL, 380, TRUE, 'ENABLED', '酒店资料提交审核、发布、下线和归档按钮', 'system', 'system'),
('HOTEL_ROOM_CREATE', 'HOTEL_ROOM', 'BUTTON', '新增房型套餐', NULL, NULL, NULL, NULL, NULL, 300, TRUE, 'ENABLED', '酒店房型套餐新增按钮', 'system', 'system'),
('HOTEL_ROOM_EDIT', 'HOTEL_ROOM', 'BUTTON', '编辑房型套餐', NULL, NULL, NULL, NULL, NULL, 290, TRUE, 'ENABLED', '酒店房型套餐编辑按钮', 'system', 'system'),
('HOTEL_ROOM_STATUS', 'HOTEL_ROOM', 'BUTTON', '变更房型状态', NULL, NULL, NULL, NULL, NULL, 280, TRUE, 'ENABLED', '酒店房型套餐提交审核、发布、下线和归档按钮', 'system', 'system'),
('HOTEL_INVENTORY_EDIT', 'HOTEL_INVENTORY', 'BUTTON', '编辑房态库存', NULL, NULL, NULL, NULL, NULL, 200, TRUE, 'ENABLED', '酒店单日房态、价格和库存编辑按钮', 'system', 'system'),
('HOTEL_RULE_CREATE', 'HOTEL_RULE', 'BUTTON', '新增入住规则', NULL, NULL, NULL, NULL, NULL, 100, TRUE, 'ENABLED', '酒店入住和取消规则新增按钮', 'system', 'system'),
('HOTEL_RULE_EDIT', 'HOTEL_RULE', 'BUTTON', '编辑入住规则', NULL, NULL, NULL, NULL, NULL, 90, TRUE, 'ENABLED', '酒店入住和取消规则编辑按钮', 'system', 'system'),
('HOTEL_RULE_STATUS', 'HOTEL_RULE', 'BUTTON', '变更规则状态', NULL, NULL, NULL, NULL, NULL, 80, TRUE, 'ENABLED', '酒店入住和取消规则状态按钮', 'system', 'system'),
('API_ADMIN_HOTEL_READ', 'HOTEL', 'API', '酒店查询接口', NULL, NULL, 'GET', '/api/admin-config/hotel/**', NULL, 360, FALSE, 'ENABLED', '酒店资料、房型、房态和入住规则查询接口', 'system', 'system'),
('API_ADMIN_HOTEL_CREATE', 'HOTEL', 'API', '酒店新增接口', NULL, NULL, 'POST', '/api/admin-config/hotel/**', NULL, 350, FALSE, 'ENABLED', '酒店资料、房型和规则新增接口', 'system', 'system'),
('API_ADMIN_HOTEL_UPDATE', 'HOTEL', 'API', '酒店编辑接口', NULL, NULL, 'PUT', '/api/admin-config/hotel/**', NULL, 340, FALSE, 'ENABLED', '酒店资料、房型、房态和规则编辑接口', 'system', 'system'),
('API_ADMIN_HOTEL_STATUS', 'HOTEL', 'API', '酒店状态接口', NULL, NULL, 'PATCH', '/api/admin-config/hotel/**', NULL, 330, FALSE, 'ENABLED', '酒店资料、房型和规则状态变更接口', 'system', 'system')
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
    'HOTEL',
    'HOTEL_PROFILE',
    'HOTEL_ROOM',
    'HOTEL_INVENTORY',
    'HOTEL_RULE',
    'HOTEL_PROFILE_CREATE',
    'HOTEL_PROFILE_EDIT',
    'HOTEL_PROFILE_STATUS',
    'HOTEL_ROOM_CREATE',
    'HOTEL_ROOM_EDIT',
    'HOTEL_ROOM_STATUS',
    'HOTEL_INVENTORY_EDIT',
    'HOTEL_RULE_CREATE',
    'HOTEL_RULE_EDIT',
    'HOTEL_RULE_STATUS',
    'API_ADMIN_HOTEL_READ',
    'API_ADMIN_HOTEL_CREATE',
    'API_ADMIN_HOTEL_UPDATE',
    'API_ADMIN_HOTEL_STATUS'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
