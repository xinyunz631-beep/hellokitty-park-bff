CREATE TABLE IF NOT EXISTS admin_promotion_publish_log (
    id BIGSERIAL PRIMARY KEY,
    publish_no VARCHAR(64) NOT NULL UNIQUE,
    publish_type VARCHAR(32) NOT NULL,
    publish_mode VARCHAR(32) NOT NULL DEFAULT 'INCREMENTAL',
    change_type VARCHAR(32) NOT NULL,
    scene_type VARCHAR(32) NOT NULL,
    target_no VARCHAR(64) NOT NULL,
    payload JSONB NOT NULL,
    redis_key VARCHAR(256) NOT NULL,
    sync_version BIGINT NOT NULL,
    publish_status VARCHAR(32) NOT NULL,
    error_message VARCHAR(1024),
    published_by VARCHAR(64),
    published_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_promotion_publish_type CHECK (publish_type IN ('ACTIVITY', 'COUPON_TEMPLATE', 'HOLIDAY')),
    CONSTRAINT ck_admin_promotion_publish_mode CHECK (publish_mode IN ('INCREMENTAL')),
    CONSTRAINT ck_admin_promotion_publish_change CHECK (change_type IN ('UPSERT', 'DISABLE', 'DELETE')),
    CONSTRAINT ck_admin_promotion_publish_scene CHECK (scene_type IN ('ALL', 'TICKET', 'MALL', 'DINING')),
    CONSTRAINT ck_admin_promotion_publish_status CHECK (publish_status IN ('SUCCESS', 'FAILED'))
);

COMMENT ON TABLE admin_promotion_publish_log IS '后台控制台促销配置发布流水表，记录活动、优惠券模板、节假日配置的增量发布过程';
COMMENT ON COLUMN admin_promotion_publish_log.id IS '自增主键';
COMMENT ON COLUMN admin_promotion_publish_log.publish_no IS '发布流水号，全局唯一';
COMMENT ON COLUMN admin_promotion_publish_log.publish_type IS '发布类型：ACTIVITY 促销活动，COUPON_TEMPLATE 优惠券模板，HOLIDAY 节假日配置';
COMMENT ON COLUMN admin_promotion_publish_log.publish_mode IS '发布模式：INCREMENTAL 增量发布';
COMMENT ON COLUMN admin_promotion_publish_log.change_type IS '变更类型：UPSERT 新增或更新，DISABLE 停用，DELETE 删除';
COMMENT ON COLUMN admin_promotion_publish_log.scene_type IS '适用场景：ALL/TICKET/MALL/DINING';
COMMENT ON COLUMN admin_promotion_publish_log.target_no IS '发布目标编号，例如活动编号、券模板编号、节假日编号';
COMMENT ON COLUMN admin_promotion_publish_log.payload IS '本次增量发布的配置快照 JSON';
COMMENT ON COLUMN admin_promotion_publish_log.redis_key IS '本次同步写入的 Redis 主 key';
COMMENT ON COLUMN admin_promotion_publish_log.sync_version IS '增量发布版本号，版本越大越新';
COMMENT ON COLUMN admin_promotion_publish_log.publish_status IS '发布状态：SUCCESS 成功，FAILED 失败';
COMMENT ON COLUMN admin_promotion_publish_log.error_message IS '失败原因';
COMMENT ON COLUMN admin_promotion_publish_log.published_by IS '发布人';
COMMENT ON COLUMN admin_promotion_publish_log.published_at IS '发布时间';
COMMENT ON COLUMN admin_promotion_publish_log.created_at IS '创建时间';
COMMENT ON COLUMN admin_promotion_publish_log.updated_at IS '更新时间';
COMMENT ON COLUMN admin_promotion_publish_log.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_admin_promotion_publish_target
    ON admin_promotion_publish_log (publish_type, scene_type, target_no, sync_version DESC);
CREATE INDEX IF NOT EXISTS idx_admin_promotion_publish_status
    ON admin_promotion_publish_log (publish_status, published_at DESC);
CREATE INDEX IF NOT EXISTS idx_admin_promotion_publish_sync_version
    ON admin_promotion_publish_log (sync_version DESC);
