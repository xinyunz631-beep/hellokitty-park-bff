CREATE INDEX IF NOT EXISTS idx_park_order_profile_user_paid
    ON park_order (user_id, order_status, paid_at DESC, order_no)
    WHERE deleted = FALSE
      AND paid_at IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_park_order_profile_external_user_paid
    ON park_order (external_user_id, order_status, paid_at DESC, order_no)
    WHERE deleted = FALSE
      AND paid_at IS NOT NULL
      AND external_user_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_park_order_fulfillment_type_order_line
    ON park_order_fulfillment (fulfillment_type, order_no, line_no);
