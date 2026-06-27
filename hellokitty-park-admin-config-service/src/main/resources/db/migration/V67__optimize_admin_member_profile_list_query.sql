CREATE INDEX IF NOT EXISTS idx_crm_member_profile_updated
    ON crm_member_profile (updated_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_promotion_member_coupon_user_available
    ON promotion_member_coupon (user_id, template_no, expired_at)
    WHERE coupon_status = 'AVAILABLE';
