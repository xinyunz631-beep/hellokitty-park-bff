CREATE TABLE IF NOT EXISTS crm_member_level_rule (
    id BIGSERIAL PRIMARY KEY,
    level_code VARCHAR(32) NOT NULL UNIQUE,
    level_name VARCHAR(64) NOT NULL,
    level_no INTEGER NOT NULL,
    growth_threshold BIGINT NOT NULL DEFAULT 0,
    badge_color VARCHAR(32),
    icon_url VARCHAR(512),
    sort_order INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    description VARCHAR(512),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_crm_member_level_no UNIQUE (level_no),
    CONSTRAINT ck_crm_member_level_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE crm_member_level_rule IS 'CRM 会员等级规则表';
COMMENT ON COLUMN crm_member_level_rule.level_code IS '等级编码，例如 L1/L2/L3';
COMMENT ON COLUMN crm_member_level_rule.level_name IS '等级名称';
COMMENT ON COLUMN crm_member_level_rule.level_no IS '等级序号，越大等级越高';
COMMENT ON COLUMN crm_member_level_rule.growth_threshold IS '升级所需成长值门槛';
COMMENT ON COLUMN crm_member_level_rule.badge_color IS '等级标识颜色';
COMMENT ON COLUMN crm_member_level_rule.icon_url IS '等级图标';

CREATE INDEX IF NOT EXISTS idx_crm_member_level_status_sort
    ON crm_member_level_rule (status, sort_order DESC, level_no ASC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS crm_member_profile (
    id BIGSERIAL PRIMARY KEY,
    member_no VARCHAR(64) NOT NULL UNIQUE,
    platform VARCHAR(32) NOT NULL,
    app_id VARCHAR(64) NOT NULL,
    external_user_id VARCHAR(128) NOT NULL,
    nick_name VARCHAR(128) NOT NULL DEFAULT '微信用户',
    avatar_url VARCHAR(512),
    phone VARCHAR(32),
    id_card_no VARCHAR(64),
    birthday DATE,
    gender VARCHAR(32) NOT NULL DEFAULT 'UNKNOWN',
    region_code VARCHAR(64),
    region_name VARCHAR(128),
    car_plate_no VARCHAR(32),
    online_store_url VARCHAR(512),
    level_code VARCHAR(32) NOT NULL DEFAULT 'L1',
    growth_value BIGINT NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_crm_member_identity UNIQUE (platform, app_id, external_user_id),
    CONSTRAINT ck_crm_member_profile_platform CHECK (platform IN ('WECHAT', 'ALIPAY')),
    CONSTRAINT ck_crm_member_profile_gender CHECK (gender IN ('MALE', 'FEMALE', 'UNKNOWN')),
    CONSTRAINT ck_crm_member_profile_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE crm_member_profile IS 'CRM 会员档案表';
COMMENT ON COLUMN crm_member_profile.member_no IS '会员编号';
COMMENT ON COLUMN crm_member_profile.external_user_id IS '微信 openId 或支付宝 userId';
COMMENT ON COLUMN crm_member_profile.growth_value IS '会员成长值';

CREATE INDEX IF NOT EXISTS idx_crm_member_profile_identity
    ON crm_member_profile (platform, app_id, external_user_id);
CREATE INDEX IF NOT EXISTS idx_crm_member_profile_level
    ON crm_member_profile (level_code, growth_value DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS crm_member_benefit (
    id BIGSERIAL PRIMARY KEY,
    benefit_no VARCHAR(64) NOT NULL UNIQUE,
    level_code VARCHAR(32) NOT NULL,
    benefit_type VARCHAR(32) NOT NULL,
    benefit_title VARCHAR(128) NOT NULL,
    benefit_summary VARCHAR(512) NOT NULL,
    icon_url VARCHAR(512),
    highlight_text VARCHAR(128),
    sort_order INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    start_at TIMESTAMPTZ,
    end_at TIMESTAMPTZ,
    description VARCHAR(1024),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_crm_member_benefit_type CHECK (benefit_type IN ('SHOPPING', 'DINING', 'BIRTHDAY', 'ACTIVITY', 'SERVICE')),
    CONSTRAINT ck_crm_member_benefit_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE crm_member_benefit IS 'CRM 会员权益配置表';
COMMENT ON COLUMN crm_member_benefit.benefit_type IS '权益类型：购物/美食/生日/活动/服务';

CREATE INDEX IF NOT EXISTS idx_crm_member_benefit_level_status
    ON crm_member_benefit (level_code, status, sort_order DESC, id DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS crm_member_address (
    id BIGSERIAL PRIMARY KEY,
    address_no VARCHAR(64) NOT NULL UNIQUE,
    member_no VARCHAR(64) NOT NULL,
    contact_name VARCHAR(64) NOT NULL,
    phone VARCHAR(32) NOT NULL,
    province_code VARCHAR(64),
    province_name VARCHAR(128),
    city_code VARCHAR(64),
    city_name VARCHAR(128),
    district_code VARCHAR(64),
    district_name VARCHAR(128),
    detail_address VARCHAR(256) NOT NULL,
    default_address BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_crm_member_address_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE crm_member_address IS 'CRM 会员收货地址表';

CREATE INDEX IF NOT EXISTS idx_crm_member_address_member
    ON crm_member_address (member_no, default_address DESC, id DESC)
    WHERE status = 'ENABLED' AND deleted = FALSE;

CREATE TABLE IF NOT EXISTS crm_member_stat (
    id BIGSERIAL PRIMARY KEY,
    member_no VARCHAR(64) NOT NULL UNIQUE,
    favorite_count INTEGER NOT NULL DEFAULT 0,
    coupon_count INTEGER NOT NULL DEFAULT 0,
    distribution_amount_cent BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0
);

COMMENT ON TABLE crm_member_stat IS 'CRM 会员中心轻量统计表';
COMMENT ON COLUMN crm_member_stat.favorite_count IS '商品收藏数';
COMMENT ON COLUMN crm_member_stat.coupon_count IS '可用优惠券数';
COMMENT ON COLUMN crm_member_stat.distribution_amount_cent IS '分销收益，单位分';

INSERT INTO crm_member_level_rule (
    level_code, level_name, level_no, growth_threshold, badge_color, sort_order, status, description, created_by
) VALUES
('L1', '初级会员', 1, 0, '#FFC23D', 100, 'ENABLED', '默认初始会员等级', 'system'),
('L2', '中级会员', 2, 6000, '#27C8D8', 90, 'ENABLED', '成长值达到 6000 自动升级', 'system'),
('L3', '高级会员', 3, 30000, '#C122F2', 80, 'ENABLED', '成长值达到 30000 自动升级', 'system')
ON CONFLICT (level_code) DO NOTHING;

INSERT INTO crm_member_benefit (
    benefit_no, level_code, benefit_type, benefit_title, benefit_summary, icon_url, highlight_text, sort_order, status, description, created_by
) VALUES
('BENEFIT_L1_SHOPPING', 'L1', 'SHOPPING', '购物特权', '线上官方商城及园内商店消费享 9.8 折', '', '9.8折', 100, 'ENABLED', '部分店铺/商品不享受权益：园外进口超市、安吉印象、园内拍照点及贴有非会员商品标签的商品', 'system'),
('BENEFIT_L1_DINING', 'L1', 'DINING', '美食特权', '园内餐厅及小食店铺消费享 9.5 折', '', '9.5折', 90, 'ENABLED', '部分餐厅不享受权益：竹间日本料理餐厅、风铃餐厅', 'system'),
('BENEFIT_L1_BIRTHDAY', 'L1', 'BIRTHDAY', '生日礼遇', '会员生日当天入园，园内商店和餐厅各可领取精美礼品 1 份', '', '1份', 80, 'ENABLED', '仅限会员本人生日当天凭身份证到指定地点领取', 'system'),
('BENEFIT_L1_ACTIVITY', 'L1', 'ACTIVITY', '活动特权', '可参与会员等级专属小游戏，获得更多好礼', '', '', 70, 'ENABLED', '会员活动权益', 'system')
ON CONFLICT (benefit_no) DO NOTHING;
