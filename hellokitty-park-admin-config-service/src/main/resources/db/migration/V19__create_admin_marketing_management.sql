DO $$
DECLARE
    marketing_table TEXT;
BEGIN
    FOREACH marketing_table IN ARRAY ARRAY[
        'admin_marketing_campaign',
        'admin_marketing_coupon_template',
        'admin_marketing_coupon_package',
        'admin_marketing_coupon_batch',
        'admin_marketing_coupon_code',
        'admin_marketing_claim_activity',
        'admin_marketing_issue_task',
        'admin_marketing_segment',
        'admin_marketing_budget',
        'admin_marketing_mutex_scheme'
    ]
    LOOP
        EXECUTE format(
            'CREATE TABLE IF NOT EXISTS %I (
                id BIGSERIAL PRIMARY KEY,
                record_id VARCHAR(96) NOT NULL UNIQUE,
                title VARCHAR(255) NOT NULL,
                publish_status VARCHAR(32) NOT NULL DEFAULT ''draft'',
                status VARCHAR(64),
                payload JSONB NOT NULL DEFAULT ''{}''::jsonb,
                operator_name VARCHAR(128) NOT NULL DEFAULT ''system'',
                created_by VARCHAR(64) NOT NULL DEFAULT ''system'',
                updated_by VARCHAR(64) NOT NULL DEFAULT ''system'',
                created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                deleted BOOLEAN NOT NULL DEFAULT FALSE,
                version INTEGER NOT NULL DEFAULT 0,
                CONSTRAINT ck_%s_publish CHECK (publish_status IN (''draft'', ''pendingReview'', ''published'', ''offline'', ''archived''))
            )',
            marketing_table,
            marketing_table
        );
        EXECUTE format('CREATE INDEX IF NOT EXISTS idx_%s_status ON %I (publish_status, status, updated_at DESC) WHERE deleted = FALSE', marketing_table, marketing_table);
        EXECUTE format('CREATE INDEX IF NOT EXISTS idx_%s_payload ON %I USING GIN (payload)', marketing_table, marketing_table);
    END LOOP;
END $$;

COMMENT ON TABLE admin_marketing_campaign IS '后台营销活动配置表';
COMMENT ON TABLE admin_marketing_coupon_template IS '后台优惠券模板配置表';
COMMENT ON TABLE admin_marketing_coupon_package IS '后台券包配置表';
COMMENT ON TABLE admin_marketing_coupon_batch IS '后台发券批次配置表';
COMMENT ON TABLE admin_marketing_coupon_code IS '后台券码记录表';
COMMENT ON TABLE admin_marketing_claim_activity IS '后台领券活动配置表';
COMMENT ON TABLE admin_marketing_issue_task IS '后台发券任务配置表';
COMMENT ON TABLE admin_marketing_segment IS '后台营销人群分组配置表';
COMMENT ON TABLE admin_marketing_budget IS '后台营销预算和核销汇总表';
COMMENT ON TABLE admin_marketing_mutex_scheme IS '后台营销共享互斥方案表';

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('MARKETING', NULL, 'MENU', '营销中心', '/customer/marketing', 'marketing/index', NULL, NULL, 'badge-percent', 850, TRUE, 'ENABLED', '活动、优惠券、券包、发券和互斥规则一级菜单', 'system', 'system'),
('MARKETING_CAMPAIGN', 'MARKETING', 'MENU', '活动', '/customer/marketing/campaigns', 'marketing/campaigns', NULL, NULL, 'calendar-star', 900, TRUE, 'ENABLED', '营销活动入口和预算配置页面', 'system', 'system'),
('MARKETING_COUPON', 'MARKETING', 'MENU', '优惠券模板', '/customer/marketing/coupons', 'marketing/coupons', NULL, NULL, 'ticket-percent', 880, TRUE, 'ENABLED', '优惠券模板、券面和适用范围页面', 'system', 'system'),
('MARKETING_COUPON_PACKAGE', 'MARKETING', 'MENU', '券包', '/customer/marketing/coupon-packages', 'marketing/coupon-packages', NULL, NULL, 'package-plus', 860, TRUE, 'ENABLED', '券包模板和会员赠送页面', 'system', 'system'),
('MARKETING_COUPON_BATCH', 'MARKETING', 'MENU', '券批次', '/customer/marketing/coupon-batches', 'marketing/coupon-batches', NULL, NULL, 'layers', 840, TRUE, 'ENABLED', '发券批次、库存和状态页面', 'system', 'system'),
('MARKETING_COUPON_CODE', 'MARKETING', 'MENU', '券码', '/customer/marketing/coupon-codes', 'marketing/coupon-codes', NULL, NULL, 'qr-code', 820, TRUE, 'ENABLED', '自有券码、三方券码和核销状态页面', 'system', 'system'),
('MARKETING_CLAIM_ACTIVITY', 'MARKETING', 'MENU', '领券活动', '/customer/marketing/claim-activities', 'marketing/claim-activities', NULL, NULL, 'hand-coins', 800, TRUE, 'ENABLED', '领券活动发布、暂停和库存同步页面', 'system', 'system'),
('MARKETING_ISSUE_TASK', 'MARKETING', 'MENU', '发券任务', '/customer/marketing/issue-tasks', 'marketing/issue-tasks', NULL, NULL, 'send', 780, TRUE, 'ENABLED', '定向、分群、导入和自动化发券任务页面', 'system', 'system'),
('MARKETING_SEGMENT', 'MARKETING', 'MENU', '人群分组', '/customer/marketing/segments', 'marketing/segments', NULL, NULL, 'users-round', 760, TRUE, 'ENABLED', '营销人群分组页面', 'system', 'system'),
('MARKETING_BUDGET', 'MARKETING', 'MENU', '预算与核销', '/customer/marketing/budgets', 'marketing/budgets', NULL, NULL, 'chart-no-axes-combined', 740, TRUE, 'ENABLED', '营销预算、券实例和核销汇总页面', 'system', 'system'),
('MARKETING_MUTEX', 'MARKETING', 'MENU', '互斥规则', '/customer/marketing/mutex-schemes', 'marketing/mutex-schemes', NULL, NULL, 'git-compare', 720, TRUE, 'ENABLED', '优惠共享互斥矩阵和特殊券规则页面', 'system', 'system'),
('MARKETING_CAMPAIGN_EDIT', 'MARKETING_CAMPAIGN', 'BUTTON', '编辑活动', NULL, NULL, NULL, NULL, NULL, 500, TRUE, 'ENABLED', '营销活动新增编辑按钮', 'system', 'system'),
('MARKETING_COUPON_EDIT', 'MARKETING_COUPON', 'BUTTON', '编辑优惠券模板', NULL, NULL, NULL, NULL, NULL, 490, TRUE, 'ENABLED', '优惠券模板新增编辑按钮', 'system', 'system'),
('MARKETING_PACKAGE_EDIT', 'MARKETING_COUPON_PACKAGE', 'BUTTON', '编辑券包', NULL, NULL, NULL, NULL, NULL, 480, TRUE, 'ENABLED', '券包新增编辑按钮', 'system', 'system'),
('MARKETING_PACKAGE_GRANT', 'MARKETING_COUPON_PACKAGE', 'BUTTON', '赠送券包', NULL, NULL, NULL, NULL, NULL, 470, TRUE, 'ENABLED', '券包赠送按钮', 'system', 'system'),
('MARKETING_BATCH_EDIT', 'MARKETING_COUPON_BATCH', 'BUTTON', '编辑券批次', NULL, NULL, NULL, NULL, NULL, 460, TRUE, 'ENABLED', '券批次新增和库存状态调整按钮', 'system', 'system'),
('MARKETING_CODE_OPERATION', 'MARKETING_COUPON_CODE', 'BUTTON', '券码操作', NULL, NULL, NULL, NULL, NULL, 450, TRUE, 'ENABLED', '券码生成、导入和状态调整按钮', 'system', 'system'),
('MARKETING_CLAIM_OPERATION', 'MARKETING_CLAIM_ACTIVITY', 'BUTTON', '领券活动操作', NULL, NULL, NULL, NULL, NULL, 440, TRUE, 'ENABLED', '领券活动发布、暂停、恢复和结束按钮', 'system', 'system'),
('MARKETING_TASK_OPERATION', 'MARKETING_ISSUE_TASK', 'BUTTON', '发券任务操作', NULL, NULL, NULL, NULL, NULL, 430, TRUE, 'ENABLED', '发券任务审批、执行、暂停和重试按钮', 'system', 'system'),
('MARKETING_SEGMENT_EDIT', 'MARKETING_SEGMENT', 'BUTTON', '编辑人群分组', NULL, NULL, NULL, NULL, NULL, 420, TRUE, 'ENABLED', '人群分组新增按钮', 'system', 'system'),
('MARKETING_MUTEX_EDIT', 'MARKETING_MUTEX', 'BUTTON', '编辑互斥规则', NULL, NULL, NULL, NULL, NULL, 410, TRUE, 'ENABLED', '共享互斥方案新增编辑按钮', 'system', 'system'),
('API_ADMIN_MARKETING_READ', 'MARKETING', 'API', '营销查询接口', NULL, NULL, 'GET', '/api/admin-config/marketing/**', NULL, 390, FALSE, 'ENABLED', '营销中心列表和详情查询接口', 'system', 'system'),
('API_ADMIN_MARKETING_CREATE', 'MARKETING', 'API', '营销新增接口', NULL, NULL, 'POST', '/api/admin-config/marketing/**', NULL, 380, FALSE, 'ENABLED', '营销活动、优惠券、券包、批次、人群和互斥方案新增接口', 'system', 'system'),
('API_ADMIN_MARKETING_UPDATE', 'MARKETING', 'API', '营销编辑接口', NULL, NULL, 'PUT', '/api/admin-config/marketing/**', NULL, 370, FALSE, 'ENABLED', '营销活动、优惠券、券包和互斥方案编辑接口', 'system', 'system'),
('API_ADMIN_MARKETING_OPERATION', 'MARKETING', 'API', '营销运营接口', NULL, NULL, 'PATCH', '/api/admin-config/marketing/**', NULL, 360, FALSE, 'ENABLED', '券批次、券码、领券活动和发券任务运营动作接口', 'system', 'system')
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
    'MARKETING',
    'MARKETING_CAMPAIGN',
    'MARKETING_COUPON',
    'MARKETING_COUPON_PACKAGE',
    'MARKETING_COUPON_BATCH',
    'MARKETING_COUPON_CODE',
    'MARKETING_CLAIM_ACTIVITY',
    'MARKETING_ISSUE_TASK',
    'MARKETING_SEGMENT',
    'MARKETING_BUDGET',
    'MARKETING_MUTEX',
    'MARKETING_CAMPAIGN_EDIT',
    'MARKETING_COUPON_EDIT',
    'MARKETING_PACKAGE_EDIT',
    'MARKETING_PACKAGE_GRANT',
    'MARKETING_BATCH_EDIT',
    'MARKETING_CODE_OPERATION',
    'MARKETING_CLAIM_OPERATION',
    'MARKETING_TASK_OPERATION',
    'MARKETING_SEGMENT_EDIT',
    'MARKETING_MUTEX_EDIT',
    'API_ADMIN_MARKETING_READ',
    'API_ADMIN_MARKETING_CREATE',
    'API_ADMIN_MARKETING_UPDATE',
    'API_ADMIN_MARKETING_OPERATION'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
