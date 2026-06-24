CREATE TABLE IF NOT EXISTS admin_access_account (
    id BIGSERIAL PRIMARY KEY,
    account_no VARCHAR(64) NOT NULL UNIQUE,
    username VARCHAR(64) NOT NULL UNIQUE,
    display_name VARCHAR(128) NOT NULL,
    phone VARCHAR(32),
    email VARCHAR(128),
    password_hash VARCHAR(512) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    super_admin BOOLEAN NOT NULL DEFAULT FALSE,
    remark VARCHAR(512),
    last_login_at TIMESTAMPTZ,
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_access_account_status CHECK (status IN ('ENABLED', 'DISABLED', 'LOCKED'))
);

COMMENT ON TABLE admin_access_account IS '后台管理平台账号表';
COMMENT ON COLUMN admin_access_account.account_no IS '账号编号，全局唯一';
COMMENT ON COLUMN admin_access_account.username IS '登录用户名，小写存储';
COMMENT ON COLUMN admin_access_account.display_name IS '后台展示名称';
COMMENT ON COLUMN admin_access_account.password_hash IS 'PBKDF2 密码摘要，不存储明文密码';
COMMENT ON COLUMN admin_access_account.status IS '账号状态：ENABLED 启用，DISABLED 禁用，LOCKED 锁定';
COMMENT ON COLUMN admin_access_account.super_admin IS '是否超级管理员';
COMMENT ON COLUMN admin_access_account.last_login_at IS '最后登录时间，后续登录链路接入后更新';
COMMENT ON COLUMN admin_access_account.deleted IS '逻辑删除标识';
COMMENT ON COLUMN admin_access_account.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_admin_access_account_status
    ON admin_access_account (status, updated_at DESC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_access_account_keyword
    ON admin_access_account (username, display_name)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_access_role (
    id BIGSERIAL PRIMARY KEY,
    role_code VARCHAR(64) NOT NULL UNIQUE,
    role_name VARCHAR(128) NOT NULL,
    role_type VARCHAR(32) NOT NULL DEFAULT 'CUSTOM',
    data_scope VARCHAR(32) NOT NULL DEFAULT 'ALL',
    sort_order INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    description VARCHAR(512),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_access_role_type CHECK (role_type IN ('SYSTEM', 'CUSTOM')),
    CONSTRAINT ck_admin_access_role_scope CHECK (data_scope IN ('ALL', 'SELF', 'DEPT', 'CUSTOM')),
    CONSTRAINT ck_admin_access_role_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE admin_access_role IS '后台管理平台角色表';
COMMENT ON COLUMN admin_access_role.role_code IS '角色编码，全局唯一';
COMMENT ON COLUMN admin_access_role.role_type IS '角色类型：SYSTEM 系统内置，CUSTOM 自定义';
COMMENT ON COLUMN admin_access_role.data_scope IS '数据范围：ALL 全部，SELF 本人，DEPT 部门，CUSTOM 自定义';
COMMENT ON COLUMN admin_access_role.sort_order IS '排序值，越大越靠前';
COMMENT ON COLUMN admin_access_role.deleted IS '逻辑删除标识';

CREATE INDEX IF NOT EXISTS idx_admin_access_role_status_sort
    ON admin_access_role (status, sort_order DESC, id DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_access_permission (
    id BIGSERIAL PRIMARY KEY,
    permission_code VARCHAR(128) NOT NULL UNIQUE,
    parent_code VARCHAR(128),
    permission_type VARCHAR(32) NOT NULL DEFAULT 'MENU',
    permission_name VARCHAR(128) NOT NULL,
    route_path VARCHAR(256),
    component VARCHAR(256),
    api_method VARCHAR(16),
    api_path VARCHAR(256),
    icon VARCHAR(128),
    sort_order INTEGER NOT NULL DEFAULT 0,
    visible BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    description VARCHAR(512),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_access_permission_type CHECK (permission_type IN ('MENU', 'BUTTON', 'API')),
    CONSTRAINT ck_admin_access_permission_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE admin_access_permission IS '后台管理平台权限资源表，统一承载菜单、按钮和 API 权限';
COMMENT ON COLUMN admin_access_permission.permission_code IS '权限编码，全局唯一';
COMMENT ON COLUMN admin_access_permission.parent_code IS '父级权限编码，根节点为空';
COMMENT ON COLUMN admin_access_permission.permission_type IS '权限类型：MENU 菜单，BUTTON 按钮，API 接口';
COMMENT ON COLUMN admin_access_permission.route_path IS '前端路由路径';
COMMENT ON COLUMN admin_access_permission.component IS '前端组件路径';
COMMENT ON COLUMN admin_access_permission.api_method IS '接口方法';
COMMENT ON COLUMN admin_access_permission.api_path IS '接口路径';
COMMENT ON COLUMN admin_access_permission.visible IS '菜单是否可见';

CREATE INDEX IF NOT EXISTS idx_admin_access_permission_parent_sort
    ON admin_access_permission (parent_code, sort_order DESC, id ASC)
    WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_admin_access_permission_type_status
    ON admin_access_permission (permission_type, status, sort_order DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_access_account_role (
    account_no VARCHAR(64) NOT NULL,
    role_code VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_no, role_code),
    CONSTRAINT fk_admin_access_account_role_account
        FOREIGN KEY (account_no) REFERENCES admin_access_account (account_no),
    CONSTRAINT fk_admin_access_account_role_role
        FOREIGN KEY (role_code) REFERENCES admin_access_role (role_code)
);

COMMENT ON TABLE admin_access_account_role IS '后台账号和角色关系表';

CREATE INDEX IF NOT EXISTS idx_admin_access_account_role_role
    ON admin_access_account_role (role_code, account_no);

CREATE TABLE IF NOT EXISTS admin_access_role_permission (
    role_code VARCHAR(64) NOT NULL,
    permission_code VARCHAR(128) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (role_code, permission_code),
    CONSTRAINT fk_admin_access_role_permission_role
        FOREIGN KEY (role_code) REFERENCES admin_access_role (role_code),
    CONSTRAINT fk_admin_access_role_permission_permission
        FOREIGN KEY (permission_code) REFERENCES admin_access_permission (permission_code)
);

COMMENT ON TABLE admin_access_role_permission IS '后台角色和权限资源关系表';

CREATE INDEX IF NOT EXISTS idx_admin_access_role_permission_permission
    ON admin_access_role_permission (permission_code, role_code);

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by
) VALUES
('ACCESS', NULL, 'MENU', '账号权限管理', '/admin/access', 'admin/access/Layout', NULL, NULL, 'shield', 900, TRUE, 'ENABLED', '后台账号权限管理根菜单', 'system'),
('ACCESS_ACCOUNT', 'ACCESS', 'MENU', '账号管理', '/admin/access/accounts', 'admin/access/accounts/index', NULL, NULL, 'user', 300, TRUE, 'ENABLED', '后台账号列表和编辑', 'system'),
('ACCESS_ACCOUNT_CREATE', 'ACCESS_ACCOUNT', 'BUTTON', '新增账号', NULL, NULL, NULL, NULL, NULL, 300, TRUE, 'ENABLED', '账号管理新增按钮', 'system'),
('ACCESS_ACCOUNT_EDIT', 'ACCESS_ACCOUNT', 'BUTTON', '编辑账号', NULL, NULL, NULL, NULL, NULL, 290, TRUE, 'ENABLED', '账号管理编辑按钮', 'system'),
('ACCESS_ACCOUNT_DELETE', 'ACCESS_ACCOUNT', 'BUTTON', '删除账号', NULL, NULL, NULL, NULL, NULL, 280, TRUE, 'ENABLED', '账号管理删除按钮', 'system'),
('ACCESS_ACCOUNT_RESET_PASSWORD', 'ACCESS_ACCOUNT', 'BUTTON', '重置密码', NULL, NULL, NULL, NULL, NULL, 270, TRUE, 'ENABLED', '账号管理重置密码按钮', 'system'),
('ACCESS_ROLE', 'ACCESS', 'MENU', '角色管理', '/admin/access/roles', 'admin/access/roles/index', NULL, NULL, 'key-round', 200, TRUE, 'ENABLED', '后台角色列表和编辑', 'system'),
('ACCESS_ROLE_CREATE', 'ACCESS_ROLE', 'BUTTON', '新增角色', NULL, NULL, NULL, NULL, NULL, 200, TRUE, 'ENABLED', '角色管理新增按钮', 'system'),
('ACCESS_ROLE_EDIT', 'ACCESS_ROLE', 'BUTTON', '编辑角色', NULL, NULL, NULL, NULL, NULL, 190, TRUE, 'ENABLED', '角色管理编辑按钮', 'system'),
('ACCESS_ROLE_DELETE', 'ACCESS_ROLE', 'BUTTON', '删除角色', NULL, NULL, NULL, NULL, NULL, 180, TRUE, 'ENABLED', '角色管理删除按钮', 'system'),
('ACCESS_PERMISSION', 'ACCESS', 'MENU', '权限资源', '/admin/access/permissions', 'admin/access/permissions/index', NULL, NULL, 'list-tree', 100, TRUE, 'ENABLED', '后台菜单、按钮、API 权限资源', 'system'),
('ACCESS_PERMISSION_CREATE', 'ACCESS_PERMISSION', 'BUTTON', '新增权限', NULL, NULL, NULL, NULL, NULL, 100, TRUE, 'ENABLED', '权限资源新增按钮', 'system'),
('ACCESS_PERMISSION_EDIT', 'ACCESS_PERMISSION', 'BUTTON', '编辑权限', NULL, NULL, NULL, NULL, NULL, 90, TRUE, 'ENABLED', '权限资源编辑按钮', 'system'),
('ACCESS_PERMISSION_DELETE', 'ACCESS_PERMISSION', 'BUTTON', '删除权限', NULL, NULL, NULL, NULL, NULL, 80, TRUE, 'ENABLED', '权限资源删除按钮', 'system'),
('API_ADMIN_ACCESS_ACCOUNT_READ', 'ACCESS_ACCOUNT', 'API', '账号查询接口', NULL, NULL, 'GET', '/api/admin-config/access/accounts/**', NULL, 60, FALSE, 'ENABLED', '账号列表、详情和权限查询接口', 'system'),
('API_ADMIN_ACCESS_ACCOUNT_WRITE', 'ACCESS_ACCOUNT', 'API', '账号写接口', NULL, NULL, 'POST', '/api/admin-config/access/accounts/**', NULL, 50, FALSE, 'ENABLED', '账号保存和密码重置接口', 'system'),
('API_ADMIN_ACCESS_ACCOUNT_DELETE', 'ACCESS_ACCOUNT', 'API', '账号删除接口', NULL, NULL, 'DELETE', '/api/admin-config/access/accounts/**', NULL, 40, FALSE, 'ENABLED', '账号删除接口', 'system'),
('API_ADMIN_ACCESS_ROLE_READ', 'ACCESS_ROLE', 'API', '角色查询接口', NULL, NULL, 'GET', '/api/admin-config/access/roles/**', NULL, 60, FALSE, 'ENABLED', '角色列表和详情接口', 'system'),
('API_ADMIN_ACCESS_ROLE_WRITE', 'ACCESS_ROLE', 'API', '角色写接口', NULL, NULL, 'POST', '/api/admin-config/access/roles/**', NULL, 50, FALSE, 'ENABLED', '角色保存接口', 'system'),
('API_ADMIN_ACCESS_ROLE_DELETE', 'ACCESS_ROLE', 'API', '角色删除接口', NULL, NULL, 'DELETE', '/api/admin-config/access/roles/**', NULL, 40, FALSE, 'ENABLED', '角色删除接口', 'system'),
('API_ADMIN_ACCESS_PERMISSION_READ', 'ACCESS_PERMISSION', 'API', '权限查询接口', NULL, NULL, 'GET', '/api/admin-config/access/permissions/**', NULL, 60, FALSE, 'ENABLED', '权限列表、树和详情接口', 'system'),
('API_ADMIN_ACCESS_PERMISSION_WRITE', 'ACCESS_PERMISSION', 'API', '权限写接口', NULL, NULL, 'POST', '/api/admin-config/access/permissions/**', NULL, 50, FALSE, 'ENABLED', '权限保存接口', 'system'),
('API_ADMIN_ACCESS_PERMISSION_DELETE', 'ACCESS_PERMISSION', 'API', '权限删除接口', NULL, NULL, 'DELETE', '/api/admin-config/access/permissions/**', NULL, 40, FALSE, 'ENABLED', '权限删除接口', 'system')
ON CONFLICT (permission_code) DO NOTHING;

INSERT INTO admin_access_role (
    role_code, role_name, role_type, data_scope, sort_order, status, description, created_by
) VALUES
('SUPER_ADMIN', '超级管理员', 'SYSTEM', 'ALL', 1000, 'ENABLED', '系统内置超级管理员角色，默认拥有全部权限资源', 'system')
ON CONFLICT (role_code) DO NOTHING;

INSERT INTO admin_access_role_permission (role_code, permission_code)
SELECT 'SUPER_ADMIN', permission_code
  FROM admin_access_permission
 WHERE permission_code IN (
    'ACCESS',
    'ACCESS_ACCOUNT',
    'ACCESS_ACCOUNT_CREATE',
    'ACCESS_ACCOUNT_EDIT',
    'ACCESS_ACCOUNT_DELETE',
    'ACCESS_ACCOUNT_RESET_PASSWORD',
    'ACCESS_ROLE',
    'ACCESS_ROLE_CREATE',
    'ACCESS_ROLE_EDIT',
    'ACCESS_ROLE_DELETE',
    'ACCESS_PERMISSION',
    'ACCESS_PERMISSION_CREATE',
    'ACCESS_PERMISSION_EDIT',
    'ACCESS_PERMISSION_DELETE',
    'API_ADMIN_ACCESS_ACCOUNT_READ',
    'API_ADMIN_ACCESS_ACCOUNT_WRITE',
    'API_ADMIN_ACCESS_ACCOUNT_DELETE',
    'API_ADMIN_ACCESS_ROLE_READ',
    'API_ADMIN_ACCESS_ROLE_WRITE',
    'API_ADMIN_ACCESS_ROLE_DELETE',
    'API_ADMIN_ACCESS_PERMISSION_READ',
    'API_ADMIN_ACCESS_PERMISSION_WRITE',
    'API_ADMIN_ACCESS_PERMISSION_DELETE'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
