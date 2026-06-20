CREATE INDEX IF NOT EXISTS idx_crm_member_profile_created
    ON crm_member_profile (created_at DESC, id DESC)
    WHERE deleted = false;
