CREATE INDEX IF NOT EXISTS idx_crm_member_profile_status_updated
    ON crm_member_profile (status, updated_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_crm_member_profile_status_visit_updated
    ON crm_member_profile (status, last_visit_at, updated_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_crm_member_profile_blacklist_updated
    ON crm_member_profile (updated_at DESC, id DESC)
    WHERE deleted = FALSE AND blacklist_flag = TRUE;

CREATE INDEX IF NOT EXISTS idx_admin_member_operation_blacklist_latest
    ON admin_member_profile_operation_log (member_no, created_at DESC, id DESC)
    WHERE operation_type = 'blacklist';
