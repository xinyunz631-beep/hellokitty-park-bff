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

CREATE INDEX IF NOT EXISTS idx_crm_member_profile_join_store_name_updated
    ON crm_member_profile (join_store_name, join_store_id, updated_at DESC)
    WHERE deleted = FALSE
      AND join_store_name IS NOT NULL
      AND join_store_name <> '';

CREATE INDEX IF NOT EXISTS idx_admin_mall_inventory_pickup_store_updated
    ON admin_mall_inventory_record (pickup_store_id, updated_at DESC)
    WHERE deleted = FALSE
      AND pickup_store_id IS NOT NULL
      AND pickup_store_id <> '';

CREATE INDEX IF NOT EXISTS idx_admin_mall_sku_warehouse_updated
    ON admin_mall_sku (warehouse_id, updated_at DESC)
    WHERE deleted = FALSE
      AND warehouse_id IS NOT NULL
      AND warehouse_id <> '';
