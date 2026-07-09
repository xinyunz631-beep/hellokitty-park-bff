CREATE INDEX IF NOT EXISTS idx_crm_member_profile_external_user_lookup
    ON crm_member_profile (external_user_id)
    WHERE deleted = FALSE
      AND external_user_id IS NOT NULL
      AND external_user_id <> '';
