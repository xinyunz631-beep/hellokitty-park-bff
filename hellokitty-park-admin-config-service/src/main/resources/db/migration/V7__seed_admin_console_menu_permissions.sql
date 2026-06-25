INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('DASHBOARD', NULL, 'MENU', '工作台', '/admin/dashboard', 'admin/dashboard/Layout', NULL, NULL, 'layout-dashboard', 1000, TRUE, 'ENABLED', '管理后台工作台一级菜单', 'system', 'system'),
('DASHBOARD_OVERVIEW', 'DASHBOARD', 'MENU', '服务概览', '/admin/dashboard/overview', 'admin/dashboard/overview/index', NULL, NULL, 'activity', 100, TRUE, 'ENABLED', '服务状态和默认配置概览页面', 'system', 'system'),
('DASHBOARD_OVERVIEW_REFRESH', 'DASHBOARD_OVERVIEW', 'BUTTON', '刷新概览', NULL, NULL, NULL, NULL, NULL, 100, TRUE, 'ENABLED', '服务概览刷新按钮', 'system', 'system'),
('API_ADMIN_STATUS_READ', 'DASHBOARD_OVERVIEW', 'API', '服务状态查询接口', NULL, NULL, 'GET', '/api/admin-config/status', NULL, 80, FALSE, 'ENABLED', '后台配置服务状态接口', 'system', 'system'),
('API_ADMIN_DEFAULTS_READ', 'DASHBOARD_OVERVIEW', 'API', '默认配置查询接口', NULL, NULL, 'GET', '/api/admin-config/defaults', NULL, 70, FALSE, 'ENABLED', '后台默认配置快照接口', 'system', 'system'),

('CONTENT', NULL, 'MENU', '内容配置', '/admin/content', 'admin/content/Layout', NULL, NULL, 'panels-top-left', 800, TRUE, 'ENABLED', 'CMS 和购票内容配置一级菜单', 'system', 'system'),
('CONTENT_CMS_RESOURCE', 'CONTENT', 'MENU', 'CMS 资源位', '/admin/content/cms-resources', 'admin/content/cms-resources/index', NULL, NULL, 'image', 300, TRUE, 'ENABLED', 'CMS 资源位配置页面', 'system', 'system'),
('CONTENT_CMS_RESOURCE_CREATE', 'CONTENT_CMS_RESOURCE', 'BUTTON', '新增资源位', NULL, NULL, NULL, NULL, NULL, 300, TRUE, 'ENABLED', 'CMS 资源位新增按钮', 'system', 'system'),
('CONTENT_CMS_RESOURCE_EDIT', 'CONTENT_CMS_RESOURCE', 'BUTTON', '编辑资源位', NULL, NULL, NULL, NULL, NULL, 290, TRUE, 'ENABLED', 'CMS 资源位编辑按钮', 'system', 'system'),
('CONTENT_CMS_RESOURCE_DELETE', 'CONTENT_CMS_RESOURCE', 'BUTTON', '删除资源位', NULL, NULL, NULL, NULL, NULL, 280, TRUE, 'ENABLED', 'CMS 资源位删除按钮', 'system', 'system'),
('API_ADMIN_CMS_RESOURCE_READ', 'CONTENT_CMS_RESOURCE', 'API', 'CMS 资源位查询接口', NULL, NULL, 'GET', '/api/admin-config/cms/resources/**', NULL, 260, FALSE, 'ENABLED', 'CMS 资源位列表、启用列表和详情接口', 'system', 'system'),
('API_ADMIN_CMS_RESOURCE_WRITE', 'CONTENT_CMS_RESOURCE', 'API', 'CMS 资源位写接口', NULL, NULL, 'POST', '/api/admin-config/cms/resources/**', NULL, 250, FALSE, 'ENABLED', 'CMS 资源位新增和编辑接口', 'system', 'system'),
('API_ADMIN_CMS_RESOURCE_DELETE', 'CONTENT_CMS_RESOURCE', 'API', 'CMS 资源位删除接口', NULL, NULL, 'DELETE', '/api/admin-config/cms/resources/**', NULL, 240, FALSE, 'ENABLED', 'CMS 资源位删除接口', 'system', 'system'),
('CONTENT_PURCHASE_MENU', 'CONTENT', 'MENU', '购票列表', '/admin/content/purchase-menus', 'admin/content/purchase-menus/index', NULL, NULL, 'ticket', 200, TRUE, 'ENABLED', '购票列表配置页面', 'system', 'system'),
('CONTENT_PURCHASE_MENU_CREATE', 'CONTENT_PURCHASE_MENU', 'BUTTON', '新增购票项', NULL, NULL, NULL, NULL, NULL, 200, TRUE, 'ENABLED', '购票列表新增按钮', 'system', 'system'),
('CONTENT_PURCHASE_MENU_EDIT', 'CONTENT_PURCHASE_MENU', 'BUTTON', '编辑购票项', NULL, NULL, NULL, NULL, NULL, 190, TRUE, 'ENABLED', '购票列表编辑按钮', 'system', 'system'),
('CONTENT_PURCHASE_MENU_DELETE', 'CONTENT_PURCHASE_MENU', 'BUTTON', '删除购票项', NULL, NULL, NULL, NULL, NULL, 180, TRUE, 'ENABLED', '购票列表删除按钮', 'system', 'system'),
('API_ADMIN_PURCHASE_MENU_READ', 'CONTENT_PURCHASE_MENU', 'API', '购票列表查询接口', NULL, NULL, 'GET', '/api/admin-config/purchase/menus/**', NULL, 160, FALSE, 'ENABLED', '购票列表和详情接口', 'system', 'system'),
('API_ADMIN_PURCHASE_MENU_WRITE', 'CONTENT_PURCHASE_MENU', 'API', '购票列表写接口', NULL, NULL, 'POST', '/api/admin-config/purchase/menus/**', NULL, 150, FALSE, 'ENABLED', '购票列表新增和编辑接口', 'system', 'system'),
('API_ADMIN_PURCHASE_MENU_DELETE', 'CONTENT_PURCHASE_MENU', 'API', '购票列表删除接口', NULL, NULL, 'DELETE', '/api/admin-config/purchase/menus/**', NULL, 140, FALSE, 'ENABLED', '购票列表删除接口', 'system', 'system'),

('CRM', NULL, 'MENU', 'CRM 配置', '/admin/crm', 'admin/crm/Layout', NULL, NULL, 'users', 700, TRUE, 'ENABLED', '会员等级、权益和 P1 功能配置一级菜单', 'system', 'system'),
('CRM_LEVEL', 'CRM', 'MENU', '会员等级', '/admin/crm/levels', 'admin/crm/levels/index', NULL, NULL, 'medal', 300, TRUE, 'ENABLED', '会员等级配置页面', 'system', 'system'),
('CRM_LEVEL_CREATE', 'CRM_LEVEL', 'BUTTON', '新增等级', NULL, NULL, NULL, NULL, NULL, 300, TRUE, 'ENABLED', '会员等级新增按钮', 'system', 'system'),
('CRM_LEVEL_EDIT', 'CRM_LEVEL', 'BUTTON', '编辑等级', NULL, NULL, NULL, NULL, NULL, 290, TRUE, 'ENABLED', '会员等级编辑按钮', 'system', 'system'),
('CRM_LEVEL_DELETE', 'CRM_LEVEL', 'BUTTON', '删除等级', NULL, NULL, NULL, NULL, NULL, 280, TRUE, 'ENABLED', '会员等级删除按钮', 'system', 'system'),
('API_ADMIN_CRM_LEVEL_READ', 'CRM_LEVEL', 'API', '会员等级查询接口', NULL, NULL, 'GET', '/api/admin-config/crm/levels/**', NULL, 260, FALSE, 'ENABLED', '会员等级列表、启用列表和详情接口', 'system', 'system'),
('API_ADMIN_CRM_LEVEL_WRITE', 'CRM_LEVEL', 'API', '会员等级写接口', NULL, NULL, 'POST', '/api/admin-config/crm/levels/**', NULL, 250, FALSE, 'ENABLED', '会员等级新增和编辑接口', 'system', 'system'),
('API_ADMIN_CRM_LEVEL_DELETE', 'CRM_LEVEL', 'API', '会员等级删除接口', NULL, NULL, 'DELETE', '/api/admin-config/crm/levels/**', NULL, 240, FALSE, 'ENABLED', '会员等级删除接口', 'system', 'system'),
('CRM_BENEFIT', 'CRM', 'MENU', '会员权益', '/admin/crm/benefits', 'admin/crm/benefits/index', NULL, NULL, 'gift', 200, TRUE, 'ENABLED', '会员权益配置页面', 'system', 'system'),
('CRM_BENEFIT_CREATE', 'CRM_BENEFIT', 'BUTTON', '新增权益', NULL, NULL, NULL, NULL, NULL, 200, TRUE, 'ENABLED', '会员权益新增按钮', 'system', 'system'),
('CRM_BENEFIT_EDIT', 'CRM_BENEFIT', 'BUTTON', '编辑权益', NULL, NULL, NULL, NULL, NULL, 190, TRUE, 'ENABLED', '会员权益编辑按钮', 'system', 'system'),
('CRM_BENEFIT_DELETE', 'CRM_BENEFIT', 'BUTTON', '删除权益', NULL, NULL, NULL, NULL, NULL, 180, TRUE, 'ENABLED', '会员权益删除按钮', 'system', 'system'),
('API_ADMIN_CRM_BENEFIT_READ', 'CRM_BENEFIT', 'API', '会员权益查询接口', NULL, NULL, 'GET', '/api/admin-config/crm/benefits/**', NULL, 160, FALSE, 'ENABLED', '会员权益列表、启用列表和详情接口', 'system', 'system'),
('API_ADMIN_CRM_BENEFIT_WRITE', 'CRM_BENEFIT', 'API', '会员权益写接口', NULL, NULL, 'POST', '/api/admin-config/crm/benefits/**', NULL, 150, FALSE, 'ENABLED', '会员权益新增和编辑接口', 'system', 'system'),
('API_ADMIN_CRM_BENEFIT_DELETE', 'CRM_BENEFIT', 'API', '会员权益删除接口', NULL, NULL, 'DELETE', '/api/admin-config/crm/benefits/**', NULL, 140, FALSE, 'ENABLED', '会员权益删除接口', 'system', 'system'),
('CRM_P1_ITEM', 'CRM', 'MENU', 'P1 功能入口', '/admin/crm/p1-items', 'admin/crm/p1-items/index', NULL, NULL, 'grid-3x3', 100, TRUE, 'ENABLED', 'P1 商城、领券、兑换、酒店和服务入口配置页面', 'system', 'system'),
('CRM_P1_ITEM_CREATE', 'CRM_P1_ITEM', 'BUTTON', '新增入口', NULL, NULL, NULL, NULL, NULL, 100, TRUE, 'ENABLED', 'P1 功能入口新增按钮', 'system', 'system'),
('CRM_P1_ITEM_EDIT', 'CRM_P1_ITEM', 'BUTTON', '编辑入口', NULL, NULL, NULL, NULL, NULL, 90, TRUE, 'ENABLED', 'P1 功能入口编辑按钮', 'system', 'system'),
('CRM_P1_ITEM_DELETE', 'CRM_P1_ITEM', 'BUTTON', '删除入口', NULL, NULL, NULL, NULL, NULL, 80, TRUE, 'ENABLED', 'P1 功能入口删除按钮', 'system', 'system'),
('API_ADMIN_CRM_P1_ITEM_READ', 'CRM_P1_ITEM', 'API', 'P1 功能入口查询接口', NULL, NULL, 'GET', '/api/admin-config/crm/p1/items/**', NULL, 60, FALSE, 'ENABLED', 'P1 功能入口列表、启用列表和详情接口', 'system', 'system'),
('API_ADMIN_CRM_P1_ITEM_WRITE', 'CRM_P1_ITEM', 'API', 'P1 功能入口写接口', NULL, NULL, 'POST', '/api/admin-config/crm/p1/items/**', NULL, 50, FALSE, 'ENABLED', 'P1 功能入口新增和编辑接口', 'system', 'system'),
('API_ADMIN_CRM_P1_ITEM_DELETE', 'CRM_P1_ITEM', 'API', 'P1 功能入口删除接口', NULL, NULL, 'DELETE', '/api/admin-config/crm/p1/items/**', NULL, 40, FALSE, 'ENABLED', 'P1 功能入口删除接口', 'system', 'system'),

('PROMOTION', NULL, 'MENU', '促销配置', '/admin/promotion', 'admin/promotion/Layout', NULL, NULL, 'badge-percent', 600, TRUE, 'ENABLED', '促销配置一级菜单', 'system', 'system'),
('PROMOTION_PUBLISH', 'PROMOTION', 'MENU', '促销发布', '/admin/promotion/publish', 'admin/promotion/publish/index', NULL, NULL, 'send', 100, TRUE, 'ENABLED', '促销配置增量发布页面', 'system', 'system'),
('PROMOTION_PUBLISH_EXECUTE', 'PROMOTION_PUBLISH', 'BUTTON', '发布配置', NULL, NULL, NULL, NULL, NULL, 100, TRUE, 'ENABLED', '促销增量发布按钮', 'system', 'system'),
('API_ADMIN_PROMOTION_PUBLISH_WRITE', 'PROMOTION_PUBLISH', 'API', '促销增量发布接口', NULL, NULL, 'POST', '/api/admin-config/promotion/publish/incremental', NULL, 80, FALSE, 'ENABLED', '促销配置增量发布接口', 'system', 'system')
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
 WHERE status = 'ENABLED'
   AND deleted = FALSE
ON CONFLICT (role_code, permission_code) DO NOTHING;
