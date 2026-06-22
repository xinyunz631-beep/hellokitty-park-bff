CREATE TABLE IF NOT EXISTS admin_hotel_inventory_audit_log (
    id BIGSERIAL PRIMARY KEY,
    audit_no VARCHAR(96) NOT NULL UNIQUE,
    batch_no VARCHAR(96),
    inventory_no VARCHAR(320) NOT NULL,
    hotel_id VARCHAR(96) NOT NULL,
    room_type_id VARCHAR(96) NOT NULL,
    rate_plan_id VARCHAR(96) NOT NULL,
    inventory_date DATE NOT NULL,
    action VARCHAR(64) NOT NULL,
    before_text TEXT,
    after_text TEXT,
    remark VARCHAR(256),
    operator_name VARCHAR(64),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    operated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0
);

COMMENT ON TABLE admin_hotel_inventory_audit_log IS '后台酒店房态价量态审计日志表';
COMMENT ON COLUMN admin_hotel_inventory_audit_log.audit_no IS '房态日志编号';
COMMENT ON COLUMN admin_hotel_inventory_audit_log.batch_no IS '批量处理批次号';
COMMENT ON COLUMN admin_hotel_inventory_audit_log.inventory_no IS '房态库存编号';

CREATE INDEX IF NOT EXISTS idx_admin_hotel_inventory_audit_scope
    ON admin_hotel_inventory_audit_log (hotel_id, room_type_id, rate_plan_id, inventory_date, operated_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_hotel_inventory_audit_batch
    ON admin_hotel_inventory_audit_log (batch_no, operated_at DESC)
    WHERE deleted = FALSE;
