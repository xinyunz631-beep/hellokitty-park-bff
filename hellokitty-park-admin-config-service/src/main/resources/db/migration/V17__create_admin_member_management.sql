ALTER TABLE crm_member_profile
    ADD COLUMN IF NOT EXISTS member_type VARCHAR(32) DEFAULT 'member',
    ADD COLUMN IF NOT EXISTS email VARCHAR(128),
    ADD COLUMN IF NOT EXISTS address VARCHAR(256),
    ADD COLUMN IF NOT EXISTS id_card_type VARCHAR(32),
    ADD COLUMN IF NOT EXISTS birthday_updated_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS source_channel VARCHAR(32),
    ADD COLUMN IF NOT EXISTS join_store_id VARCHAR(64),
    ADD COLUMN IF NOT EXISTS join_store_name VARCHAR(128),
    ADD COLUMN IF NOT EXISTS first_card_brand_name VARCHAR(128),
    ADD COLUMN IF NOT EXISTS remark VARCHAR(512),
    ADD COLUMN IF NOT EXISTS points_balance BIGINT DEFAULT 0,
    ADD COLUMN IF NOT EXISTS pending_points BIGINT,
    ADD COLUMN IF NOT EXISTS expiring_points BIGINT,
    ADD COLUMN IF NOT EXISTS points_expire_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS order_count INTEGER,
    ADD COLUMN IF NOT EXISTS paid_amount_cent BIGINT,
    ADD COLUMN IF NOT EXISTS card_balance_cent BIGINT,
    ADD COLUMN IF NOT EXISTS principal_balance_cent BIGINT,
    ADD COLUMN IF NOT EXISTS gift_balance_cent BIGINT,
    ADD COLUMN IF NOT EXISTS frozen_balance_cent BIGINT,
    ADD COLUMN IF NOT EXISTS member_tags JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS segment_tags JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS risk_flags JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS blacklist_flag BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS last_visit_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS last_order_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS registered_at TIMESTAMPTZ;

COMMENT ON COLUMN crm_member_profile.member_type IS '管理后台会员类型：visitor/member/paidMember';
COMMENT ON COLUMN crm_member_profile.risk_flags IS '管理后台风险标签 JSON';
COMMENT ON COLUMN crm_member_profile.blacklist_flag IS '管理后台黑名单标识';

ALTER TABLE crm_member_level_rule
    ADD COLUMN IF NOT EXISTS points_multiplier DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS qualify_period_days INTEGER,
    ADD COLUMN IF NOT EXISTS retain_period_days INTEGER,
    ADD COLUMN IF NOT EXISTS grace_period_days INTEGER,
    ADD COLUMN IF NOT EXISTS downgrade_policy VARCHAR(32),
    ADD COLUMN IF NOT EXISTS linked_benefit_nos JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS publish_status VARCHAR(32) NOT NULL DEFAULT 'published',
    ADD COLUMN IF NOT EXISTS channels JSONB NOT NULL DEFAULT '["miniProgram"]'::jsonb,
    ADD COLUMN IF NOT EXISTS effective_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS expired_at TIMESTAMPTZ;

COMMENT ON COLUMN crm_member_level_rule.publish_status IS '管理后台发布状态';

ALTER TABLE crm_member_benefit
    ADD COLUMN IF NOT EXISTS target_level_codes JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS linked_coupon_template_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS linked_object_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS claim_mode VARCHAR(32),
    ADD COLUMN IF NOT EXISTS quota_per_member INTEGER,
    ADD COLUMN IF NOT EXISTS reset_period VARCHAR(32),
    ADD COLUMN IF NOT EXISTS usage_window_days INTEGER,
    ADD COLUMN IF NOT EXISTS granted_member_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS used_member_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS last_granted_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS claim_records JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS grant_batches JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS publish_status VARCHAR(32) NOT NULL DEFAULT 'published',
    ADD COLUMN IF NOT EXISTS channels JSONB NOT NULL DEFAULT '["miniProgram"]'::jsonb,
    ADD COLUMN IF NOT EXISTS effective_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS expired_at TIMESTAMPTZ;

COMMENT ON COLUMN crm_member_benefit.publish_status IS '管理后台发布状态';

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_constraint
         WHERE conname = 'ck_crm_member_benefit_type'
           AND conrelid = 'public.crm_member_benefit'::regclass
    ) THEN
        ALTER TABLE crm_member_benefit DROP CONSTRAINT ck_crm_member_benefit_type;
    END IF;
END $$;

ALTER TABLE crm_member_benefit
    ADD CONSTRAINT ck_crm_member_benefit_type CHECK (
        benefit_type IN ('SHOPPING', 'DINING', 'BIRTHDAY', 'ACTIVITY', 'SERVICE', 'PARKING', 'COUPON_PACK', 'DISCOUNT')
    );

ALTER TABLE crm_member_address
    ADD COLUMN IF NOT EXISTS location_name VARCHAR(128),
    ADD COLUMN IF NOT EXISTS address_tag VARCHAR(64),
    ADD COLUMN IF NOT EXISTS address_limit INTEGER;

ALTER TABLE crm_entry_config_item
    ADD COLUMN IF NOT EXISTS share_image_url VARCHAR(512),
    ADD COLUMN IF NOT EXISTS original_points_cost INTEGER,
    ADD COLUMN IF NOT EXISTS exchanged_count INTEGER,
    ADD COLUMN IF NOT EXISTS limit_per_member INTEGER,
    ADD COLUMN IF NOT EXISTS fulfillment_type VARCHAR(32),
    ADD COLUMN IF NOT EXISTS target_member_level_codes JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS rule_items JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS detail_html TEXT,
    ADD COLUMN IF NOT EXISTS publish_status VARCHAR(32) NOT NULL DEFAULT 'published',
    ADD COLUMN IF NOT EXISTS channels JSONB NOT NULL DEFAULT '["miniProgram"]'::jsonb;

CREATE TABLE IF NOT EXISTS admin_member_profile_operation_log (
    id BIGSERIAL PRIMARY KEY,
    operation_no VARCHAR(96) NOT NULL UNIQUE,
    member_no VARCHAR(64) NOT NULL,
    operation_type VARCHAR(64) NOT NULL,
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    reason VARCHAR(512),
    remark VARCHAR(512),
    operator_name VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE admin_member_profile_operation_log IS '管理后台会员档案运营动作日志';

CREATE INDEX IF NOT EXISTS idx_admin_member_operation_member
    ON admin_member_profile_operation_log (member_no, created_at DESC);

CREATE TABLE IF NOT EXISTS admin_member_growth_record (
    id BIGSERIAL PRIMARY KEY,
    record_id VARCHAR(96) NOT NULL UNIQUE,
    member_no VARCHAR(64) NOT NULL,
    biz_type VARCHAR(64) NOT NULL,
    biz_no VARCHAR(96) NOT NULL,
    title VARCHAR(128) NOT NULL,
    growth_value BIGINT NOT NULL DEFAULT 0,
    points_value BIGINT,
    change_type VARCHAR(32) NOT NULL DEFAULT 'increase',
    points_status VARCHAR(32),
    balance_after BIGINT,
    expire_at TIMESTAMPTZ,
    store_name VARCHAR(128),
    operator_name VARCHAR(64),
    pos_terminal_id VARCHAR(64),
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark VARCHAR(512),
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_member_growth_change CHECK (change_type IN ('increase', 'decrease'))
);

COMMENT ON TABLE admin_member_growth_record IS '管理后台会员成长值记录表';

CREATE INDEX IF NOT EXISTS idx_admin_member_growth_member
    ON admin_member_growth_record (member_no, occurred_at DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_member_growth_scheme (
    id BIGSERIAL PRIMARY KEY,
    scheme_id VARCHAR(96) NOT NULL UNIQUE,
    scheme_name VARCHAR(128) NOT NULL,
    member_scheme_id VARCHAR(96),
    member_scheme_name VARCHAR(128),
    scheme_status VARCHAR(32) NOT NULL DEFAULT 'enabled',
    publish_status VARCHAR(32) NOT NULL DEFAULT 'draft',
    level_codes JSONB NOT NULL DEFAULT '[]'::jsonb,
    transaction_types JSONB NOT NULL DEFAULT '[]'::jsonb,
    settlement_base VARCHAR(32) NOT NULL DEFAULT 'paidAmount',
    base_amount_cent BIGINT,
    growth_value BIGINT NOT NULL DEFAULT 0,
    points_linked BOOLEAN NOT NULL DEFAULT FALSE,
    points_multiplier DOUBLE PRECISION,
    expire_mode VARCHAR(32) NOT NULL DEFAULT 'never',
    expire_after_days INTEGER,
    expire_at DATE,
    max_daily_times INTEGER,
    member_daily_cap INTEGER,
    total_daily_cap INTEGER,
    downgrade_policy VARCHAR(32),
    rules JSONB NOT NULL DEFAULT '[]'::jsonb,
    channels JSONB NOT NULL DEFAULT '["miniProgram"]'::jsonb,
    effective_at TIMESTAMPTZ,
    expired_at TIMESTAMPTZ,
    description VARCHAR(1024),
    operator_name VARCHAR(64),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_member_growth_scheme_status CHECK (scheme_status IN ('enabled', 'disabled')),
    CONSTRAINT ck_admin_member_growth_scheme_publish CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived'))
);

COMMENT ON TABLE admin_member_growth_scheme IS '管理后台会员成长值方案表';

CREATE INDEX IF NOT EXISTS idx_admin_member_growth_scheme_status
    ON admin_member_growth_scheme (scheme_status, publish_status, updated_at DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_member_code_writeoff (
    id BIGSERIAL PRIMARY KEY,
    record_id VARCHAR(96) NOT NULL UNIQUE,
    member_no VARCHAR(64) NOT NULL,
    write_off_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    store_name VARCHAR(128),
    operator_name VARCHAR(64),
    pos_terminal_id VARCHAR(64),
    device_id VARCHAR(64),
    verification_method VARCHAR(32),
    id_card_masked VARCHAR(64),
    result VARCHAR(32) NOT NULL DEFAULT 'success',
    business_type VARCHAR(64),
    business_no VARCHAR(96),
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0
);

COMMENT ON TABLE admin_member_code_writeoff IS '管理后台会员码核销流水表';

CREATE INDEX IF NOT EXISTS idx_admin_member_code_writeoff_member
    ON admin_member_code_writeoff (member_no, write_off_at DESC)
    WHERE deleted = FALSE;

INSERT INTO admin_member_growth_scheme (
    scheme_id, scheme_name, scheme_status, publish_status, level_codes, transaction_types,
    settlement_base, growth_value, points_linked, expire_mode, rules, channels,
    description, operator_name, created_by, updated_by
) VALUES (
    'growth_default_trade',
    '默认交易成长值方案',
    'enabled',
    'published',
    '["L1","L2","L3"]'::jsonb,
    '["ticketOrder","mallOrder","hotelOrder"]'::jsonb,
    'paidAmount',
    1,
    TRUE,
    'never',
    '[{"ruleId":"growth_trade_paid","sceneName":"交易支付完成","sourceType":"consumption","transactionType":"ticketOrder","settlementBase":"paidAmount","growthValue":1,"effectiveAfter":"paid"}]'::jsonb,
    '["miniProgram"]'::jsonb,
    '按支付金额入账成长值，具体倍率由等级配置控制。',
    'system',
    'system',
    'system'
)
ON CONFLICT (scheme_id) DO NOTHING;

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('MEMBER', NULL, 'MENU', '会员中心', '/customer/member', 'member/index', NULL, NULL, 'users', 720, TRUE, 'ENABLED', '会员档案、等级、权益、成长值、会员码、地址和入口配置一级菜单', 'system', 'system'),
('MEMBER_PROFILE', 'MEMBER', 'MENU', '会员档案', '/customer/member/profile', 'member/profile', NULL, NULL, 'user', 700, TRUE, 'ENABLED', '会员档案查询和运营动作页面', 'system', 'system'),
('MEMBER_BENEFIT', 'MEMBER', 'MENU', '会员权益', '/customer/member/benefits', 'member/benefits', NULL, NULL, 'gift', 600, TRUE, 'ENABLED', '会员权益配置和发放页面', 'system', 'system'),
('MEMBER_LEVEL', 'MEMBER', 'MENU', '等级积分', '/customer/member/points', 'member/points', NULL, NULL, 'medal', 500, TRUE, 'ENABLED', '会员等级和积分规则页面', 'system', 'system'),
('MEMBER_GROWTH', 'MEMBER', 'MENU', '成长值方案', '/customer/member/growth-schemes', 'member/growth-schemes', NULL, NULL, 'trending-up', 400, TRUE, 'ENABLED', '会员成长值方案和记录页面', 'system', 'system'),
('MEMBER_CODE', 'MEMBER', 'MENU', '会员码', '/customer/member/codes', 'member/codes', NULL, NULL, 'qr-code', 300, TRUE, 'ENABLED', '会员码和核销流水页面', 'system', 'system'),
('MEMBER_ADDRESS', 'MEMBER', 'MENU', '地址视图', '/customer/member/addresses', 'member/addresses', NULL, NULL, 'map-pin', 200, TRUE, 'ENABLED', '会员收货地址查询页面', 'system', 'system'),
('MEMBER_ENTRY_ITEM', 'MEMBER', 'MENU', '会员功能入口', '/customer/member/entries', 'member/entries', NULL, NULL, 'grid-3x3', 100, TRUE, 'ENABLED', '会员中心商城、券、兑换、酒店和服务入口页面', 'system', 'system'),
('MEMBER_PROFILE_OPERATION', 'MEMBER_PROFILE', 'BUTTON', '会员运营动作', NULL, NULL, NULL, NULL, NULL, 700, TRUE, 'ENABLED', '会员调级、调账、手机号变更、冻结和黑名单按钮', 'system', 'system'),
('MEMBER_BENEFIT_EDIT', 'MEMBER_BENEFIT', 'BUTTON', '编辑会员权益', NULL, NULL, NULL, NULL, NULL, 600, TRUE, 'ENABLED', '会员权益新增编辑按钮', 'system', 'system'),
('MEMBER_BENEFIT_GRANT', 'MEMBER_BENEFIT', 'BUTTON', '发放会员权益', NULL, NULL, NULL, NULL, NULL, 590, TRUE, 'ENABLED', '会员权益批量发放按钮', 'system', 'system'),
('MEMBER_LEVEL_EDIT', 'MEMBER_LEVEL', 'BUTTON', '编辑会员等级', NULL, NULL, NULL, NULL, NULL, 500, TRUE, 'ENABLED', '会员等级新增编辑按钮', 'system', 'system'),
('MEMBER_GROWTH_EDIT', 'MEMBER_GROWTH', 'BUTTON', '编辑成长方案', NULL, NULL, NULL, NULL, NULL, 400, TRUE, 'ENABLED', '会员成长值方案新增编辑和启停按钮', 'system', 'system'),
('MEMBER_ENTRY_ITEM_EDIT', 'MEMBER_ENTRY_ITEM', 'BUTTON', '编辑会员入口', NULL, NULL, NULL, NULL, NULL, 100, TRUE, 'ENABLED', '会员功能入口新增编辑按钮', 'system', 'system'),
('API_ADMIN_MEMBER_READ', 'MEMBER', 'API', '会员查询接口', NULL, NULL, 'GET', '/api/admin-config/members/**', NULL, 360, FALSE, 'ENABLED', '会员档案、权益、等级、成长值、会员码、地址和入口查询接口', 'system', 'system'),
('API_ADMIN_MEMBER_CREATE', 'MEMBER', 'API', '会员新增接口', NULL, NULL, 'POST', '/api/admin-config/members/**', NULL, 350, FALSE, 'ENABLED', '会员权益、等级、成长方案和入口新增接口', 'system', 'system'),
('API_ADMIN_MEMBER_UPDATE', 'MEMBER', 'API', '会员编辑接口', NULL, NULL, 'PUT', '/api/admin-config/members/**', NULL, 340, FALSE, 'ENABLED', '会员权益、等级、成长方案和入口编辑接口', 'system', 'system'),
('API_ADMIN_MEMBER_OPERATION', 'MEMBER_PROFILE', 'API', '会员运营接口', NULL, NULL, 'PATCH', '/api/admin-config/members/**', NULL, 330, FALSE, 'ENABLED', '会员运营动作和状态变更接口', 'system', 'system')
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
    'MEMBER',
    'MEMBER_PROFILE',
    'MEMBER_BENEFIT',
    'MEMBER_LEVEL',
    'MEMBER_GROWTH',
    'MEMBER_CODE',
    'MEMBER_ADDRESS',
    'MEMBER_ENTRY_ITEM',
    'MEMBER_PROFILE_OPERATION',
    'MEMBER_BENEFIT_EDIT',
    'MEMBER_BENEFIT_GRANT',
    'MEMBER_LEVEL_EDIT',
    'MEMBER_GROWTH_EDIT',
    'MEMBER_ENTRY_ITEM_EDIT',
    'API_ADMIN_MEMBER_READ',
    'API_ADMIN_MEMBER_CREATE',
    'API_ADMIN_MEMBER_UPDATE',
    'API_ADMIN_MEMBER_OPERATION'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
