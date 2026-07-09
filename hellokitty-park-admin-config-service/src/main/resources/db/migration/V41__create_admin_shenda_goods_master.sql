CREATE TABLE IF NOT EXISTS admin_shenda_goods_master (
    id BIGSERIAL PRIMARY KEY,
    goods_code VARCHAR(96) NOT NULL,
    goods_name VARCHAR(256) NOT NULL,
    goods_type VARCHAR(96) NOT NULL DEFAULT '',
    external_fid VARCHAR(96) NOT NULL DEFAULT '',
    model VARCHAR(128) NOT NULL DEFAULT '',
    sell_price_cent BIGINT NOT NULL DEFAULT 0,
    brand_name VARCHAR(128) NOT NULL DEFAULT '',
    business_scene VARCHAR(32) NOT NULL DEFAULT 'MALL',
    source_method VARCHAR(96) NOT NULL DEFAULT '',
    source_trace_id VARCHAR(96) NOT NULL DEFAULT '',
    raw_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    pulled_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_shenda_goods_master_code UNIQUE (goods_code),
    CONSTRAINT ck_admin_shenda_goods_master_scene CHECK (business_scene IN ('MALL', 'HOTEL', 'COUPON')),
    CONSTRAINT ck_admin_shenda_goods_master_price CHECK (sell_price_cent >= 0)
);

COMMENT ON TABLE admin_shenda_goods_master IS '深大商品基础信息归档表，用于保存一次性/增量拉取的外部商品主数据';
COMMENT ON COLUMN admin_shenda_goods_master.goods_code IS '深大商品编码 GOODSCODE';
COMMENT ON COLUMN admin_shenda_goods_master.goods_type IS '深大商品类型 GOODSTYPE';
COMMENT ON COLUMN admin_shenda_goods_master.external_fid IS '深大商品 FID';
COMMENT ON COLUMN admin_shenda_goods_master.business_scene IS '业务归类：MALL 商城、HOTEL 酒店、COUPON 券';
COMMENT ON COLUMN admin_shenda_goods_master.source_method IS '来源 METHOD，例如 getJxcGoodsInfo';
COMMENT ON COLUMN admin_shenda_goods_master.source_trace_id IS '本次拉取链路 traceId';
COMMENT ON COLUMN admin_shenda_goods_master.raw_payload IS '深大原始行数据快照';

CREATE INDEX IF NOT EXISTS idx_admin_shenda_goods_master_scene
    ON admin_shenda_goods_master (business_scene, updated_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_shenda_goods_master_type
    ON admin_shenda_goods_master (goods_type, updated_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_shenda_goods_master_trace
    ON admin_shenda_goods_master (source_trace_id, id)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_shenda_goods_master_raw
    ON admin_shenda_goods_master USING GIN (raw_payload)
    WHERE deleted = FALSE;
