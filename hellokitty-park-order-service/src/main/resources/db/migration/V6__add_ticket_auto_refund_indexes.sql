CREATE INDEX IF NOT EXISTS idx_park_order_ticket_auto_refund
    ON park_order (scene_type, order_status, refund_status, order_no)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_park_order_item_visit_date
    ON park_order_item ((attributes ->> 'visitDate'), order_no);
