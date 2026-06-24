CREATE INDEX IF NOT EXISTS idx_crm_member_profile_phone_exact
    ON crm_member_profile (phone)
    WHERE phone IS NOT NULL AND phone <> '' AND deleted = FALSE;
