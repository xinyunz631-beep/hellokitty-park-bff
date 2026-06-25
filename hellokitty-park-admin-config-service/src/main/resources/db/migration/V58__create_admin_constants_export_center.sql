CREATE TABLE IF NOT EXISTS admin_constant_group (
    id BIGSERIAL PRIMARY KEY,
    group_id VARCHAR(64) NOT NULL,
    group_code VARCHAR(128) NOT NULL,
    group_name VARCHAR(160) NOT NULL,
    biz_domain VARCHAR(64) NOT NULL DEFAULT 'GENERAL',
    scene_code VARCHAR(96),
    config_type VARCHAR(32) NOT NULL DEFAULT 'OPTION_LIST',
    control_type VARCHAR(64) NOT NULL DEFAULT 'select',
    allow_custom_item BOOLEAN NOT NULL DEFAULT TRUE,
    allow_delete BOOLEAN NOT NULL DEFAULT TRUE,
    linkable BOOLEAN NOT NULL DEFAULT TRUE,
    default_linked BOOLEAN NOT NULL DEFAULT TRUE,
    system_built_in BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    sort_order INTEGER NOT NULL DEFAULT 0,
    remark VARCHAR(512),
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_constant_group_id UNIQUE (group_id),
    CONSTRAINT ck_admin_constant_group_type CHECK (config_type IN ('OPTION_LIST', 'SINGLE_VALUE')),
    CONSTRAINT ck_admin_constant_group_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE admin_constant_group IS '管理后台全局常量分组表';
COMMENT ON COLUMN admin_constant_group.group_code IS '常量分组编码，前端和业务引用使用';
COMMENT ON COLUMN admin_constant_group.config_type IS '配置类型：OPTION_LIST 多选项，SINGLE_VALUE 单值';
COMMENT ON COLUMN admin_constant_group.linkable IS '是否允许业务记录按 itemId/itemCode 关联最新值';
COMMENT ON COLUMN admin_constant_group.default_linked IS '业务引用默认是否使用关联读取';

CREATE UNIQUE INDEX IF NOT EXISTS uk_admin_constant_group_code
    ON admin_constant_group (group_code)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_constant_group_scene
    ON admin_constant_group (biz_domain, scene_code, status, sort_order DESC, id DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_constant_item (
    id BIGSERIAL PRIMARY KEY,
    item_id VARCHAR(64) NOT NULL,
    group_id VARCHAR(64) NOT NULL,
    group_code VARCHAR(128) NOT NULL,
    item_code VARCHAR(128) NOT NULL,
    label VARCHAR(160) NOT NULL,
    value VARCHAR(512) NOT NULL,
    extra JSONB NOT NULL DEFAULT '{}'::jsonb,
    default_flag BOOLEAN NOT NULL DEFAULT FALSE,
    system_built_in BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    sort_order INTEGER NOT NULL DEFAULT 0,
    remark VARCHAR(512),
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_constant_item_id UNIQUE (item_id),
    CONSTRAINT ck_admin_constant_item_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE admin_constant_item IS '管理后台全局常量项表';
COMMENT ON COLUMN admin_constant_item.group_code IS '冗余分组编码，方便业务快照和查询';
COMMENT ON COLUMN admin_constant_item.extra IS '常量项扩展字段 JSON，例如颜色、标签、设备配置';

CREATE UNIQUE INDEX IF NOT EXISTS uk_admin_constant_item_group_code
    ON admin_constant_item (group_id, item_code)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_constant_item_group
    ON admin_constant_item (group_code, status, sort_order DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_constant_item_extra
    ON admin_constant_item USING GIN (extra)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_constant_reference (
    id BIGSERIAL PRIMARY KEY,
    reference_id VARCHAR(96) NOT NULL,
    source_type VARCHAR(96) NOT NULL,
    source_id VARCHAR(128) NOT NULL,
    source_name VARCHAR(160),
    group_code VARCHAR(128) NOT NULL,
    item_id VARCHAR(64),
    item_code VARCHAR(128),
    label_snapshot VARCHAR(160),
    value_snapshot VARCHAR(512),
    linked BOOLEAN NOT NULL DEFAULT TRUE,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_constant_reference_id UNIQUE (reference_id)
);

COMMENT ON TABLE admin_constant_reference IS '业务对象引用全局常量项的快照表';
COMMENT ON COLUMN admin_constant_reference.linked IS 'TRUE 表示读取最新常量项，FALSE 表示保留历史快照';

CREATE INDEX IF NOT EXISTS idx_admin_constant_reference_item
    ON admin_constant_reference (item_id, source_type, updated_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_constant_reference_source
    ON admin_constant_reference (source_type, source_id, group_code)
    WHERE deleted = FALSE;

INSERT INTO admin_constant_group (
    group_id, group_code, group_name, biz_domain, scene_code, config_type, control_type,
    allow_custom_item, allow_delete, linkable, default_linked, system_built_in,
    status, sort_order, remark, operator_name, created_by, updated_by
)
SELECT v.group_id, v.group_code, v.group_name, v.biz_domain, v.scene_code, v.config_type, v.control_type,
       v.allow_custom_item, v.allow_delete, v.linkable, v.default_linked, TRUE,
       'ENABLED', v.sort_order, v.remark, 'system', 'system', 'system'
  FROM (
    VALUES
    ('ACG_TICKET_PRODUCT_TAG', 'ticket.productTag', '票务商品标签', 'TICKET', 'TICKET', 'OPTION_LIST', 'tag', TRUE, FALSE, TRUE, TRUE, 500, '票务商品展示标签，如热门、年卡、快速通'),
    ('ACG_TICKET_ENTRY_ADDRESS', 'ticket.entryAddress', '票务入园地址', 'TICKET', 'TICKET', 'OPTION_LIST', 'select', TRUE, FALSE, TRUE, TRUE, 490, '票务入园地址候选项'),
    ('ACG_TICKET_SERVICE_PHONE', 'ticket.servicePhone', '票务客服电话', 'TICKET', 'TICKET', 'SINGLE_VALUE', 'input', TRUE, FALSE, TRUE, TRUE, 480, '票务客服电话配置'),
    ('ACG_TICKET_POS_TERMINAL', 'ticket.posTerminal', '票务 POS 终端', 'TICKET', 'TICKET', 'OPTION_LIST', 'select', TRUE, FALSE, TRUE, TRUE, 470, '线下票务 POS 终端候选项'),
    ('ACG_TICKET_GATE_DEVICE', 'ticket.gateDevice', '票务闸机设备', 'TICKET', 'TICKET', 'OPTION_LIST', 'select', TRUE, FALSE, TRUE, TRUE, 460, '票务闸机设备候选项')
  ) AS v(group_id, group_code, group_name, biz_domain, scene_code, config_type, control_type,
         allow_custom_item, allow_delete, linkable, default_linked, sort_order, remark)
 WHERE NOT EXISTS (
       SELECT 1
         FROM admin_constant_group g
        WHERE g.group_code = v.group_code
          AND g.deleted = FALSE
 );

WITH seed_items(item_id, group_code, item_code, label, value, extra, default_flag, sort_order, remark) AS (
    VALUES
    ('ACI_TICKET_TAG_STANDARD', 'ticket.productTag', 'standard', '标准票', 'standard', '{"color":"#1677ff"}'::jsonb, TRUE, 500, '标准票标签'),
    ('ACI_TICKET_TAG_HOT', 'ticket.productTag', 'hot', '热门', 'hot', '{"color":"#ff4d4f"}'::jsonb, FALSE, 490, '热门标签'),
    ('ACI_TICKET_TAG_ANNUAL_CARD', 'ticket.productTag', 'annualCard', '年卡', 'annualCard', '{"color":"#e83e8c"}'::jsonb, FALSE, 480, '年卡标签'),
    ('ACI_TICKET_TAG_FAST_PASS', 'ticket.productTag', 'fastPass', '快速通', 'fastPass', '{"color":"#13c2c2"}'::jsonb, FALSE, 470, '快速通标签'),
    ('ACI_TICKET_ENTRY_MAIN_GATE', 'ticket.entryAddress', 'mainGate', '天使小镇大门', '浙江安吉县昌硕街道天使大道1号', '{}'::jsonb, TRUE, 500, '默认入园地址'),
    ('ACI_TICKET_SERVICE_PHONE', 'ticket.servicePhone', 'official', '客服电话', '4009778899', '{}'::jsonb, TRUE, 500, '默认客服电话'),
    ('ACI_TICKET_POS_DEFAULT', 'ticket.posTerminal', 'default', '默认 POS 终端', 'default', '{}'::jsonb, TRUE, 500, '默认线下 POS 终端'),
    ('ACI_TICKET_GATE_MAIN', 'ticket.gateDevice', 'mainGate', '主入口闸机', 'mainGate', '{}'::jsonb, TRUE, 500, '默认主入口闸机')
)
INSERT INTO admin_constant_item (
    item_id, group_id, group_code, item_code, label, value, extra, default_flag,
    system_built_in, status, sort_order, remark, operator_name, created_by, updated_by
)
SELECT s.item_id, g.group_id, s.group_code, s.item_code, s.label, s.value, s.extra, s.default_flag,
       TRUE, 'ENABLED', s.sort_order, s.remark, 'system', 'system', 'system'
  FROM seed_items s
  JOIN admin_constant_group g
    ON g.group_code = s.group_code
   AND g.deleted = FALSE
 WHERE NOT EXISTS (
       SELECT 1
         FROM admin_constant_item i
        WHERE i.group_id = g.group_id
          AND i.item_code = s.item_code
          AND i.deleted = FALSE
 );

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('API_ADMIN_CONSTANT_READ', 'SYSTEM_CONFIG', 'API', '全局常量查询接口', NULL, NULL,
 'GET', '/api/admin-config/constants/**', NULL, 65, FALSE, 'ENABLED',
 '全局常量分组、常量项、引用和解析查询接口', 'system', 'system'),
('API_ADMIN_CONSTANT_CREATE', 'SYSTEM_CONFIG', 'API', '全局常量新增接口', NULL, NULL,
 'POST', '/api/admin-config/constants/**', NULL, 55, FALSE, 'ENABLED',
 '全局常量分组和常量项新增接口', 'system', 'system'),
('API_ADMIN_CONSTANT_UPDATE', 'SYSTEM_CONFIG', 'API', '全局常量编辑接口', NULL, NULL,
 'PUT', '/api/admin-config/constants/**', NULL, 45, FALSE, 'ENABLED',
 '全局常量分组和常量项编辑接口', 'system', 'system'),
('API_ADMIN_CONSTANT_DELETE', 'SYSTEM_CONFIG', 'API', '全局常量删除接口', NULL, NULL,
 'DELETE', '/api/admin-config/constants/**', NULL, 35, FALSE, 'ENABLED',
 '全局常量分组和常量项删除接口', 'system', 'system'),
('API_ADMIN_EXPORT_CENTER_READ', 'SYSTEM_CONFIG', 'API', '导出下载中心查询接口', NULL, NULL,
 'GET', '/api/admin-config/export-center/tasks/**', NULL, 64, FALSE, 'ENABLED',
 '非订单财务导出任务聚合查询和下载接口', 'system', 'system'),
('API_ADMIN_EXPORT_CENTER_RETRY', 'SYSTEM_CONFIG', 'API', '导出下载中心重试接口', NULL, NULL,
 'POST', '/api/admin-config/export-center/tasks/**', NULL, 54, FALSE, 'ENABLED',
 '失败导出任务重试接口', 'system', 'system')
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
VALUES
('SUPER_ADMIN', 'API_ADMIN_CONSTANT_READ'),
('SUPER_ADMIN', 'API_ADMIN_CONSTANT_CREATE'),
('SUPER_ADMIN', 'API_ADMIN_CONSTANT_UPDATE'),
('SUPER_ADMIN', 'API_ADMIN_CONSTANT_DELETE'),
('SUPER_ADMIN', 'API_ADMIN_EXPORT_CENTER_READ'),
('SUPER_ADMIN', 'API_ADMIN_EXPORT_CENTER_RETRY')
ON CONFLICT (role_code, permission_code) DO NOTHING;
