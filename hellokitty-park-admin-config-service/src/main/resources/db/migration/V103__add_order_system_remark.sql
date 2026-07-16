ALTER TABLE park_order
    ADD COLUMN IF NOT EXISTS system_remark VARCHAR(512);

COMMENT ON COLUMN park_order.system_remark IS '后台订单系统备注，用于内部追溯和客房通知单特殊说明，不覆盖订单原 remark';
