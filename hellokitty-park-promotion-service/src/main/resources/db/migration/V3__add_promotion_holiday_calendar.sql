ALTER TABLE promotion_activity
    ADD COLUMN IF NOT EXISTS holiday_available BOOLEAN NOT NULL DEFAULT TRUE;

COMMENT ON COLUMN promotion_activity.holiday_available IS '节假日是否可用：TRUE 可用，FALSE 节假日不参与该活动';

ALTER TABLE promotion_coupon_template
    ADD COLUMN IF NOT EXISTS holiday_available BOOLEAN NOT NULL DEFAULT TRUE;

COMMENT ON COLUMN promotion_coupon_template.holiday_available IS '节假日是否可用：TRUE 可用，FALSE 节假日不允许使用该券';

CREATE TABLE IF NOT EXISTS promotion_holiday_calendar (
    id BIGSERIAL PRIMARY KEY,
    holiday_no VARCHAR(64) NOT NULL UNIQUE,
    scene_type VARCHAR(32) NOT NULL DEFAULT 'ALL',
    holiday_date DATE NOT NULL,
    holiday_name VARCHAR(128) NOT NULL,
    holiday_type VARCHAR(32) NOT NULL,
    promotion_available BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    description VARCHAR(512),
    sync_version BIGINT NOT NULL DEFAULT 0,
    last_sync_at TIMESTAMPTZ,
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_promotion_holiday_scene_date UNIQUE (scene_type, holiday_date),
    CONSTRAINT ck_promotion_holiday_scene CHECK (scene_type IN ('ALL', 'TICKET', 'MALL', 'DINING')),
    CONSTRAINT ck_promotion_holiday_type CHECK (holiday_type IN ('LEGAL_HOLIDAY', 'WEEKEND', 'MAKEUP_WORKDAY', 'PARK_SPECIAL_DAY', 'BLACKOUT_DAY'))
);

COMMENT ON TABLE promotion_holiday_calendar IS '促销节假日日历表，维护节假日、闭园日、特殊运营日是否允许使用促销';
COMMENT ON COLUMN promotion_holiday_calendar.id IS '自增主键';
COMMENT ON COLUMN promotion_holiday_calendar.holiday_no IS '节假日配置业务编号，全局唯一';
COMMENT ON COLUMN promotion_holiday_calendar.scene_type IS '适用场景：ALL 全场景，TICKET 门票，MALL 乐园商城，DINING 园区餐饮';
COMMENT ON COLUMN promotion_holiday_calendar.holiday_date IS '节假日或特殊运营日期';
COMMENT ON COLUMN promotion_holiday_calendar.holiday_name IS '日期名称，例如劳动节、春节、闭园维护日';
COMMENT ON COLUMN promotion_holiday_calendar.holiday_type IS '日期类型：LEGAL_HOLIDAY 法定节假日，WEEKEND 周末，MAKEUP_WORKDAY 调休工作日，PARK_SPECIAL_DAY 园区特殊运营日，BLACKOUT_DAY 促销黑名单日';
COMMENT ON COLUMN promotion_holiday_calendar.promotion_available IS '当天是否允许使用促销：TRUE 允许，FALSE 不允许';
COMMENT ON COLUMN promotion_holiday_calendar.status IS '状态：ENABLED 启用，DISABLED 停用';
COMMENT ON COLUMN promotion_holiday_calendar.description IS '业务说明';
COMMENT ON COLUMN promotion_holiday_calendar.sync_version IS '控制台增量发布版本号，版本越大越新';
COMMENT ON COLUMN promotion_holiday_calendar.last_sync_at IS '最近一次同步到 Redis 的时间';
COMMENT ON COLUMN promotion_holiday_calendar.created_by IS '创建人';
COMMENT ON COLUMN promotion_holiday_calendar.updated_by IS '最后更新人';
COMMENT ON COLUMN promotion_holiday_calendar.created_at IS '创建时间';
COMMENT ON COLUMN promotion_holiday_calendar.updated_at IS '更新时间';
COMMENT ON COLUMN promotion_holiday_calendar.deleted IS '逻辑删除标识';
COMMENT ON COLUMN promotion_holiday_calendar.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_promotion_holiday_scene_date
    ON promotion_holiday_calendar (scene_type, holiday_date, status);
CREATE INDEX IF NOT EXISTS idx_promotion_holiday_sync_version
    ON promotion_holiday_calendar (sync_version);

INSERT INTO promotion_holiday_calendar (
    holiday_no, scene_type, holiday_date, holiday_name, holiday_type,
    promotion_available, status, description, sync_version, last_sync_at, created_by
) VALUES
('HOLIDAY_ALL_20260501', 'ALL', DATE '2026-05-01', '劳动节促销可用日', 'LEGAL_HOLIDAY', TRUE, 'ENABLED', '劳动节全场景默认允许使用促销', 1, CURRENT_TIMESTAMP, 'system'),
('HOLIDAY_TICKET_20260502', 'TICKET', DATE '2026-05-02', '劳动节门票促销日', 'LEGAL_HOLIDAY', TRUE, 'ENABLED', '门票场景节假日促销可用', 1, CURRENT_TIMESTAMP, 'system'),
('HOLIDAY_DINING_20260505', 'DINING', DATE '2026-05-05', '餐饮促销黑名单日', 'BLACKOUT_DAY', FALSE, 'ENABLED', '餐饮高峰日关闭促销试算', 1, CURRENT_TIMESTAMP, 'system')
ON CONFLICT (holiday_no) DO NOTHING;
