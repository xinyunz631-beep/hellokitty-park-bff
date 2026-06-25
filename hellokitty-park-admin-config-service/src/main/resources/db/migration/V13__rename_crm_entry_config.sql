DO $$
BEGIN
    IF to_regclass('public.crm_entry_config_item') IS NULL
        AND to_regclass('public.crm_p1_config_item') IS NOT NULL THEN
        ALTER TABLE public.crm_p1_config_item RENAME TO crm_entry_config_item;
    END IF;
END $$;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_constraint
         WHERE conname = 'crm_p1_config_item_pkey'
           AND conrelid = 'public.crm_entry_config_item'::regclass
    ) THEN
        ALTER TABLE public.crm_entry_config_item
            RENAME CONSTRAINT crm_p1_config_item_pkey TO crm_entry_config_item_pkey;
    END IF;

    IF EXISTS (
        SELECT 1 FROM pg_constraint
         WHERE conname = 'crm_p1_config_item_item_no_key'
           AND conrelid = 'public.crm_entry_config_item'::regclass
    ) THEN
        ALTER TABLE public.crm_entry_config_item
            RENAME CONSTRAINT crm_p1_config_item_item_no_key TO crm_entry_config_item_item_no_key;
    END IF;

    IF EXISTS (
        SELECT 1 FROM pg_constraint
         WHERE conname = 'ck_crm_p1_item_type'
           AND conrelid = 'public.crm_entry_config_item'::regclass
    ) THEN
        ALTER TABLE public.crm_entry_config_item
            RENAME CONSTRAINT ck_crm_p1_item_type TO ck_crm_entry_item_type;
    END IF;

    IF EXISTS (
        SELECT 1 FROM pg_constraint
         WHERE conname = 'ck_crm_p1_item_status'
           AND conrelid = 'public.crm_entry_config_item'::regclass
    ) THEN
        ALTER TABLE public.crm_entry_config_item
            RENAME CONSTRAINT ck_crm_p1_item_status TO ck_crm_entry_item_status;
    END IF;

    IF EXISTS (
        SELECT 1 FROM pg_constraint
         WHERE conname = 'ck_crm_p1_item_stock'
           AND conrelid = 'public.crm_entry_config_item'::regclass
    ) THEN
        ALTER TABLE public.crm_entry_config_item
            RENAME CONSTRAINT ck_crm_p1_item_stock TO ck_crm_entry_item_stock;
    END IF;
END $$;

DO $$
BEGIN
    IF to_regclass('public.idx_crm_p1_config_item_type_status') IS NOT NULL
        AND to_regclass('public.idx_crm_entry_config_item_type_status') IS NULL THEN
        ALTER INDEX public.idx_crm_p1_config_item_type_status
            RENAME TO idx_crm_entry_config_item_type_status;
    END IF;

    IF to_regclass('public.idx_crm_p1_config_item_no') IS NOT NULL
        AND to_regclass('public.idx_crm_entry_config_item_no') IS NULL THEN
        ALTER INDEX public.idx_crm_p1_config_item_no
            RENAME TO idx_crm_entry_config_item_no;
    END IF;
END $$;

DO $$
BEGIN
    IF to_regclass('public.crm_p1_config_item_id_seq') IS NOT NULL
        AND to_regclass('public.crm_entry_config_item_id_seq') IS NULL THEN
        ALTER SEQUENCE public.crm_p1_config_item_id_seq
            RENAME TO crm_entry_config_item_id_seq;
    END IF;
END $$;

COMMENT ON TABLE public.crm_entry_config_item IS 'CRM 会员功能入口配置表，承载小程序商城、领券、兑换、酒店和服务工具入口';
COMMENT ON COLUMN public.crm_entry_config_item.item_no IS '配置编号，全局唯一，例如 MALL_OFFICIAL';
COMMENT ON COLUMN public.crm_entry_config_item.item_type IS '配置类型：MALL 商城，COUPON 领券，EXCHANGE 兑换，HOTEL 酒店，SERVICE 服务入口';
COMMENT ON COLUMN public.crm_entry_config_item.item_name IS '配置名称';
COMMENT ON COLUMN public.crm_entry_config_item.subtitle IS '副标题或营销说明';
COMMENT ON COLUMN public.crm_entry_config_item.image_url IS '图片地址';
COMMENT ON COLUMN public.crm_entry_config_item.link_type IS '跳转类型：PAGE/URL/MINI_PROGRAM';
COMMENT ON COLUMN public.crm_entry_config_item.link_target IS '跳转目标';
COMMENT ON COLUMN public.crm_entry_config_item.price_cent IS '价格，单位分，酒店/商品类可用';
COMMENT ON COLUMN public.crm_entry_config_item.original_price_cent IS '原价，单位分';
COMMENT ON COLUMN public.crm_entry_config_item.points_cost IS '兑换所需成长值或 K 币';
COMMENT ON COLUMN public.crm_entry_config_item.stock_total IS '总库存';
COMMENT ON COLUMN public.crm_entry_config_item.stock_available IS '可用库存';
COMMENT ON COLUMN public.crm_entry_config_item.badge_text IS '角标文案';
COMMENT ON COLUMN public.crm_entry_config_item.tag_text IS '标签文案';
COMMENT ON COLUMN public.crm_entry_config_item.extra_payload IS '扩展 JSON 字符串，前端可按 item_type 解析';

UPDATE admin_access_permission
   SET description = '会员等级、权益和会员功能入口配置一级菜单',
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE permission_code = 'CRM';

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('CRM_ENTRY_ITEM', 'CRM', 'MENU', '会员功能入口', '/admin/crm/entry-items', 'admin/crm/entry-items/index', NULL, NULL, 'grid-3x3', 100, TRUE, 'ENABLED', '商城、领券、兑换、酒店和服务入口配置页面', 'system', 'system'),
('CRM_ENTRY_ITEM_CREATE', 'CRM_ENTRY_ITEM', 'BUTTON', '新增入口', NULL, NULL, NULL, NULL, NULL, 100, TRUE, 'ENABLED', '会员功能入口新增按钮', 'system', 'system'),
('CRM_ENTRY_ITEM_EDIT', 'CRM_ENTRY_ITEM', 'BUTTON', '编辑入口', NULL, NULL, NULL, NULL, NULL, 90, TRUE, 'ENABLED', '会员功能入口编辑按钮', 'system', 'system'),
('CRM_ENTRY_ITEM_DELETE', 'CRM_ENTRY_ITEM', 'BUTTON', '删除入口', NULL, NULL, NULL, NULL, NULL, 80, TRUE, 'ENABLED', '会员功能入口删除按钮', 'system', 'system'),
('API_ADMIN_CRM_ENTRY_ITEM_READ', 'CRM_ENTRY_ITEM', 'API', '会员功能入口查询接口', NULL, NULL, 'GET', '/api/admin-config/crm/entries/items/**', NULL, 60, FALSE, 'ENABLED', '会员功能入口列表、启用列表和详情接口', 'system', 'system'),
('API_ADMIN_CRM_ENTRY_ITEM_WRITE', 'CRM_ENTRY_ITEM', 'API', '会员功能入口写接口', NULL, NULL, 'POST', '/api/admin-config/crm/entries/items/**', NULL, 50, FALSE, 'ENABLED', '会员功能入口新增和编辑接口', 'system', 'system'),
('API_ADMIN_CRM_ENTRY_ITEM_DELETE', 'CRM_ENTRY_ITEM', 'API', '会员功能入口删除接口', NULL, NULL, 'DELETE', '/api/admin-config/crm/entries/items/**', NULL, 40, FALSE, 'ENABLED', '会员功能入口删除接口', 'system', 'system')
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
SELECT role_code,
       CASE permission_code
           WHEN 'CRM_P1_ITEM' THEN 'CRM_ENTRY_ITEM'
           WHEN 'CRM_P1_ITEM_CREATE' THEN 'CRM_ENTRY_ITEM_CREATE'
           WHEN 'CRM_P1_ITEM_EDIT' THEN 'CRM_ENTRY_ITEM_EDIT'
           WHEN 'CRM_P1_ITEM_DELETE' THEN 'CRM_ENTRY_ITEM_DELETE'
           WHEN 'API_ADMIN_CRM_P1_ITEM_READ' THEN 'API_ADMIN_CRM_ENTRY_ITEM_READ'
           WHEN 'API_ADMIN_CRM_P1_ITEM_WRITE' THEN 'API_ADMIN_CRM_ENTRY_ITEM_WRITE'
           WHEN 'API_ADMIN_CRM_P1_ITEM_DELETE' THEN 'API_ADMIN_CRM_ENTRY_ITEM_DELETE'
       END
  FROM admin_access_role_permission
 WHERE permission_code IN (
    'CRM_P1_ITEM',
    'CRM_P1_ITEM_CREATE',
    'CRM_P1_ITEM_EDIT',
    'CRM_P1_ITEM_DELETE',
    'API_ADMIN_CRM_P1_ITEM_READ',
    'API_ADMIN_CRM_P1_ITEM_WRITE',
    'API_ADMIN_CRM_P1_ITEM_DELETE'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;

INSERT INTO admin_access_role_permission (role_code, permission_code)
SELECT 'SUPER_ADMIN', permission_code
  FROM admin_access_permission
 WHERE permission_code IN (
    'CRM_ENTRY_ITEM',
    'CRM_ENTRY_ITEM_CREATE',
    'CRM_ENTRY_ITEM_EDIT',
    'CRM_ENTRY_ITEM_DELETE',
    'API_ADMIN_CRM_ENTRY_ITEM_READ',
    'API_ADMIN_CRM_ENTRY_ITEM_WRITE',
    'API_ADMIN_CRM_ENTRY_ITEM_DELETE'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;

DELETE FROM admin_access_role_permission
 WHERE permission_code IN (
    'CRM_P1_ITEM',
    'CRM_P1_ITEM_CREATE',
    'CRM_P1_ITEM_EDIT',
    'CRM_P1_ITEM_DELETE',
    'API_ADMIN_CRM_P1_ITEM_READ',
    'API_ADMIN_CRM_P1_ITEM_WRITE',
    'API_ADMIN_CRM_P1_ITEM_DELETE'
 );

DELETE FROM admin_access_permission
 WHERE permission_code IN (
    'CRM_P1_ITEM',
    'CRM_P1_ITEM_CREATE',
    'CRM_P1_ITEM_EDIT',
    'CRM_P1_ITEM_DELETE',
    'API_ADMIN_CRM_P1_ITEM_READ',
    'API_ADMIN_CRM_P1_ITEM_WRITE',
    'API_ADMIN_CRM_P1_ITEM_DELETE'
 );
