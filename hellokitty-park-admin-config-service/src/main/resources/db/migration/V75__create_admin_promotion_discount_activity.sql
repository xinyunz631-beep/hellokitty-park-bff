CREATE TABLE IF NOT EXISTS admin_marketing_promotion_discount_activity (
    id BIGSERIAL PRIMARY KEY,
    record_id VARCHAR(96) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    publish_status VARCHAR(32) NOT NULL DEFAULT 'draft',
    status VARCHAR(64),
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_marketing_promotion_discount_activity_publish
        CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived'))
);

CREATE INDEX IF NOT EXISTS idx_admin_marketing_promotion_discount_activity_status
    ON admin_marketing_promotion_discount_activity (publish_status, status, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_marketing_promotion_discount_activity_payload
    ON admin_marketing_promotion_discount_activity USING GIN (payload);

COMMENT ON TABLE admin_marketing_promotion_discount_activity IS '后台活动中心促销折扣活动配置表';

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('API_ADMIN_ACTIVITY_CENTER_PROMOTION_DISCOUNT_READ', 'MARKETING', 'API', '活动中心促销折扣查询接口', NULL, NULL, 'GET', '/api/admin-config/activity-center/promotion-discount-activities/**', NULL, 355, FALSE, 'ENABLED', '活动中心促销折扣活动列表、详情、效果和日志查询', 'system', 'system'),
('API_ADMIN_ACTIVITY_CENTER_PROMOTION_DISCOUNT_CREATE', 'MARKETING', 'API', '活动中心促销折扣新增接口', NULL, NULL, 'POST', '/api/admin-config/activity-center/promotion-discount-activities/**', NULL, 354, FALSE, 'ENABLED', '活动中心促销折扣活动创建、发布检查和试算预览', 'system', 'system'),
('API_ADMIN_ACTIVITY_CENTER_PROMOTION_DISCOUNT_UPDATE', 'MARKETING', 'API', '活动中心促销折扣编辑接口', NULL, NULL, 'PUT', '/api/admin-config/activity-center/promotion-discount-activities/**', NULL, 353, FALSE, 'ENABLED', '活动中心促销折扣活动编辑', 'system', 'system'),
('API_ADMIN_ACTIVITY_CENTER_PROMOTION_DISCOUNT_OPERATION', 'MARKETING', 'API', '活动中心促销折扣操作接口', NULL, NULL, 'PATCH', '/api/admin-config/activity-center/promotion-discount-activities/**', NULL, 352, FALSE, 'ENABLED', '活动中心促销折扣发布、暂停、恢复和结束', 'system', 'system')
ON CONFLICT (permission_code) DO UPDATE SET
    parent_code = EXCLUDED.parent_code,
    permission_type = EXCLUDED.permission_type,
    permission_name = EXCLUDED.permission_name,
    route_path = EXCLUDED.route_path,
    component = EXCLUDED.component,
    api_method = EXCLUDED.api_method,
    api_path = EXCLUDED.api_path,
    icon = EXCLUDED.icon,
    sort_order = EXCLUDED.sort_order,
    visible = EXCLUDED.visible,
    status = EXCLUDED.status,
    description = EXCLUDED.description,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_access_permission.version + 1;

INSERT INTO admin_access_role_permission (role_code, permission_code)
SELECT 'SUPER_ADMIN', permission_code
  FROM admin_access_permission
 WHERE permission_code IN (
    'API_ADMIN_ACTIVITY_CENTER_PROMOTION_DISCOUNT_READ',
    'API_ADMIN_ACTIVITY_CENTER_PROMOTION_DISCOUNT_CREATE',
    'API_ADMIN_ACTIVITY_CENTER_PROMOTION_DISCOUNT_UPDATE',
    'API_ADMIN_ACTIVITY_CENTER_PROMOTION_DISCOUNT_OPERATION'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
