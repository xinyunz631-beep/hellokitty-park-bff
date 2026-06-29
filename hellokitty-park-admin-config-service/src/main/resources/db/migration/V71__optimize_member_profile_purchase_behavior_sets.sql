CREATE INDEX IF NOT EXISTS idx_park_order_profile_scene_paid
    ON park_order (scene_type, paid_at DESC, order_no, user_id, external_user_id)
    WHERE deleted = FALSE
      AND paid_at IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_member_annual_card_profile_created
    ON member_annual_card (created_at DESC, member_no, user_id, external_user_id, order_no)
    WHERE deleted = FALSE;
