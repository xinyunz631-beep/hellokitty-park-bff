CREATE TABLE IF NOT EXISTS admin_third_party_coupon_template (
    id BIGSERIAL PRIMARY KEY,
    third_party_coupon_id VARCHAR(96) NOT NULL,
    coupon_name VARCHAR(160) NOT NULL,
    provider_code VARCHAR(64) NOT NULL DEFAULT '',
    provider_name VARCHAR(128) NOT NULL DEFAULT '',
    coupon_type VARCHAR(32) NOT NULL DEFAULT 'exchange',
    template_status VARCHAR(32) NOT NULL DEFAULT 'draft',
    publish_status VARCHAR(32) NOT NULL DEFAULT 'draft',
    face_value_cent BIGINT NOT NULL DEFAULT 0,
    sale_price_cent BIGINT NOT NULL DEFAULT 0,
    valid_start_at TIMESTAMPTZ,
    valid_end_at TIMESTAMPTZ,
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_third_party_coupon_template_id UNIQUE (third_party_coupon_id),
    CONSTRAINT ck_admin_third_party_coupon_template_status CHECK (
        template_status IN ('draft', 'enabled', 'disabled', 'archived')
    ),
    CONSTRAINT ck_admin_third_party_coupon_template_publish CHECK (
        publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived')
    ),
    CONSTRAINT ck_admin_third_party_coupon_template_amount CHECK (
        face_value_cent >= 0 AND sale_price_cent >= 0
    ),
    CONSTRAINT ck_admin_third_party_coupon_template_valid_time CHECK (
        valid_end_at IS NULL OR valid_start_at IS NULL OR valid_end_at > valid_start_at
    )
);

COMMENT ON TABLE admin_third_party_coupon_template IS '管理后台三方兑换券模板表，只承载后台库存管理，不对接供应商核销生命周期';
COMMENT ON COLUMN admin_third_party_coupon_template.third_party_coupon_id IS '三方券模板业务 ID，对应接口 thirdPartyCouponId';
COMMENT ON COLUMN admin_third_party_coupon_template.provider_code IS '三方券来源编码，仅用于后台库存归类，不触发供应商调用';
COMMENT ON COLUMN admin_third_party_coupon_template.template_status IS '模板运营状态：draft/enabled/disabled/archived';
COMMENT ON COLUMN admin_third_party_coupon_template.payload IS '模板扩展配置快照 JSON，不写入会员 openId、手机号等敏感身份';

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_template_status
    ON admin_third_party_coupon_template (template_status, publish_status, updated_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_template_provider
    ON admin_third_party_coupon_template (provider_code, updated_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_template_payload
    ON admin_third_party_coupon_template USING GIN (payload)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_third_party_coupon_batch (
    id BIGSERIAL PRIMARY KEY,
    batch_id VARCHAR(96) NOT NULL,
    third_party_coupon_id VARCHAR(96) NOT NULL,
    batch_name VARCHAR(160) NOT NULL,
    provider_batch_no VARCHAR(128) NOT NULL DEFAULT '',
    import_file_name VARCHAR(256) NOT NULL DEFAULT '',
    batch_status VARCHAR(32) NOT NULL DEFAULT 'draft',
    upload_status VARCHAR(32) NOT NULL DEFAULT 'pending',
    total_count INTEGER NOT NULL DEFAULT 0,
    success_count INTEGER NOT NULL DEFAULT 0,
    fail_count INTEGER NOT NULL DEFAULT 0,
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_third_party_coupon_batch_id UNIQUE (batch_id),
    CONSTRAINT ck_admin_third_party_coupon_batch_status CHECK (
        batch_status IN ('draft', 'active', 'paused', 'closed', 'voided', 'archived')
    ),
    CONSTRAINT ck_admin_third_party_coupon_batch_upload_status CHECK (
        upload_status IN ('pending', 'processing', 'completed', 'partialFailed', 'failed')
    ),
    CONSTRAINT ck_admin_third_party_coupon_batch_counter CHECK (
        total_count >= 0
        AND success_count >= 0
        AND fail_count >= 0
    )
);

COMMENT ON TABLE admin_third_party_coupon_batch IS '管理后台三方券导入批次表，和 CRM 发券任务/会员券实例解耦';
COMMENT ON COLUMN admin_third_party_coupon_batch.batch_id IS '三方券导入批次业务 ID';
COMMENT ON COLUMN admin_third_party_coupon_batch.third_party_coupon_id IS '所属三方券模板 ID';
COMMENT ON COLUMN admin_third_party_coupon_batch.provider_batch_no IS '供应商或业务侧原始批次号，仅用于库存追踪';
COMMENT ON COLUMN admin_third_party_coupon_batch.upload_status IS '本批次最近一次导入处理状态';

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_batch_template
    ON admin_third_party_coupon_batch (third_party_coupon_id, updated_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_batch_status
    ON admin_third_party_coupon_batch (batch_status, upload_status, updated_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_batch_payload
    ON admin_third_party_coupon_batch USING GIN (payload)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_third_party_coupon_upload_record (
    id BIGSERIAL PRIMARY KEY,
    upload_record_id VARCHAR(96) NOT NULL,
    batch_id VARCHAR(96) NOT NULL,
    file_name VARCHAR(256) NOT NULL DEFAULT '',
    file_url VARCHAR(1024),
    status VARCHAR(32) NOT NULL DEFAULT 'completed',
    total_count INTEGER NOT NULL DEFAULT 0,
    success_count INTEGER NOT NULL DEFAULT 0,
    fail_count INTEGER NOT NULL DEFAULT 0,
    failure_snapshot JSONB NOT NULL DEFAULT '[]'::jsonb,
    submit_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at TIMESTAMPTZ,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_third_party_coupon_upload_record_id UNIQUE (upload_record_id),
    CONSTRAINT ck_admin_third_party_coupon_upload_record_status CHECK (
        status IN ('completed', 'partialFailed', 'failed')
    ),
    CONSTRAINT ck_admin_third_party_coupon_upload_record_counter CHECK (
        total_count >= 0
        AND success_count >= 0
        AND fail_count >= 0
    )
);

COMMENT ON TABLE admin_third_party_coupon_upload_record IS '管理后台三方券导入上传记录表，保存导入结果和失败行快照';
COMMENT ON COLUMN admin_third_party_coupon_upload_record.failure_snapshot IS '失败行快照 JSON，供失败明细导出，不写入会员敏感身份';

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_upload_record_batch
    ON admin_third_party_coupon_upload_record (batch_id, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_upload_record_status
    ON admin_third_party_coupon_upload_record (status, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_third_party_coupon_code (
    id BIGSERIAL PRIMARY KEY,
    code_record_id VARCHAR(96) NOT NULL,
    batch_id VARCHAR(96) NOT NULL,
    third_party_coupon_id VARCHAR(96) NOT NULL,
    coupon_code VARCHAR(160) NOT NULL,
    coupon_password VARCHAR(160) NOT NULL DEFAULT '',
    external_coupon_no VARCHAR(160) NOT NULL DEFAULT '',
    code_status VARCHAR(32) NOT NULL DEFAULT 'available',
    valid_start_at TIMESTAMPTZ,
    valid_end_at TIMESTAMPTZ,
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_third_party_coupon_code_id UNIQUE (code_record_id),
    CONSTRAINT ck_admin_third_party_coupon_code_status CHECK (
        code_status IN ('available', 'locked', 'used', 'voided', 'expired', 'failed')
    ),
    CONSTRAINT ck_admin_third_party_coupon_code_valid_time CHECK (
        valid_end_at IS NULL OR valid_start_at IS NULL OR valid_end_at > valid_start_at
    )
);

COMMENT ON TABLE admin_third_party_coupon_code IS '管理后台三方券码库存表，库存生命周期独立于 CRM 会员券实例';
COMMENT ON COLUMN admin_third_party_coupon_code.coupon_code IS '三方兑换券码，后台库存和导出使用';
COMMENT ON COLUMN admin_third_party_coupon_code.code_status IS '库存码状态：available/locked/used/voided/expired/failed';
COMMENT ON COLUMN admin_third_party_coupon_code.payload IS '码扩展快照 JSON，例如供应商行号、备注、失败原因';

CREATE UNIQUE INDEX IF NOT EXISTS uk_admin_third_party_coupon_code_value
    ON admin_third_party_coupon_code (coupon_code)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_code_batch_status
    ON admin_third_party_coupon_code (batch_id, code_status, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_code_template_status
    ON admin_third_party_coupon_code (third_party_coupon_id, code_status, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_code_external
    ON admin_third_party_coupon_code (external_coupon_no)
    WHERE external_coupon_no <> '' AND deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_code_payload
    ON admin_third_party_coupon_code USING GIN (payload)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_third_party_coupon_export_task (
    id BIGSERIAL PRIMARY KEY,
    export_id VARCHAR(96) NOT NULL,
    export_type VARCHAR(32) NOT NULL,
    batch_id VARCHAR(96) NOT NULL DEFAULT '',
    upload_record_id VARCHAR(96) NOT NULL DEFAULT '',
    export_format VARCHAR(16) NOT NULL DEFAULT 'csv',
    status VARCHAR(32) NOT NULL DEFAULT 'finished',
    download_url VARCHAR(1024),
    file_path VARCHAR(1024),
    filters_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    columns_snapshot JSONB NOT NULL DEFAULT '[]'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    failure_reason VARCHAR(1024),
    finished_at TIMESTAMPTZ,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_third_party_coupon_export_task_id UNIQUE (export_id),
    CONSTRAINT ck_admin_third_party_coupon_export_type CHECK (
        export_type IN ('failures', 'codes')
    ),
    CONSTRAINT ck_admin_third_party_coupon_export_format CHECK (
        export_format IN ('csv')
    ),
    CONSTRAINT ck_admin_third_party_coupon_export_status CHECK (
        status IN ('queued', 'processing', 'finished', 'failed')
    )
);

COMMENT ON TABLE admin_third_party_coupon_export_task IS '管理后台三方券失败明细和码清单导出任务表';
COMMENT ON COLUMN admin_third_party_coupon_export_task.export_type IS '导出类型：failures 失败明细，codes 码清单';
COMMENT ON COLUMN admin_third_party_coupon_export_task.download_url IS '导出文件下载地址';

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_export_task_batch
    ON admin_third_party_coupon_export_task (batch_id, export_type, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_third_party_coupon_export_task_upload
    ON admin_third_party_coupon_export_task (upload_record_id, created_at DESC, id DESC)
    WHERE upload_record_id <> '' AND deleted = FALSE;

INSERT INTO admin_access_permission (
    permission_code, parent_code, permission_type, permission_name, route_path, component,
    api_method, api_path, icon, sort_order, visible, status, description, created_by, updated_by
) VALUES
('MARKETING_THIRD_PARTY_COUPON', 'MARKETING', 'MENU', '三方券库存', '/customer/marketing/third-party-coupons',
 'marketing/third-party-coupons', NULL, NULL, 'ticket-check', 830, TRUE, 'ENABLED',
 '三方兑换券模板、导入批次、码库存和导出记录页面', 'system', 'system'),
('MARKETING_THIRD_PARTY_COUPON_EDIT', 'MARKETING_THIRD_PARTY_COUPON', 'BUTTON', '编辑三方券模板', NULL, NULL,
 NULL, NULL, NULL, 465, TRUE, 'ENABLED', '三方券模板新增、编辑和运营按钮', 'system', 'system'),
('MARKETING_THIRD_PARTY_COUPON_BATCH', 'MARKETING_THIRD_PARTY_COUPON', 'BUTTON', '导入三方券批次', NULL, NULL,
 NULL, NULL, NULL, 455, TRUE, 'ENABLED', '三方券导入批次新增、作废和导出按钮', 'system', 'system'),
('API_ADMIN_MARKETING_THIRD_PARTY_COUPON_READ', 'MARKETING_THIRD_PARTY_COUPON', 'API', '三方券查询接口', NULL, NULL,
 'GET', '/api/admin-config/marketing/third-party-coupons/**', NULL, 389, FALSE, 'ENABLED',
 '三方券模板、批次、上传记录、统计和码库存查询接口', 'system', 'system'),
('API_ADMIN_MARKETING_THIRD_PARTY_COUPON_WRITE', 'MARKETING_THIRD_PARTY_COUPON', 'API', '三方券写入接口', NULL, NULL,
 'POST', '/api/admin-config/marketing/third-party-coupons/**', NULL, 388, FALSE, 'ENABLED',
 '三方券模板和导入批次创建接口', 'system', 'system'),
('API_ADMIN_MARKETING_THIRD_PARTY_COUPON_OPERATION', 'MARKETING_THIRD_PARTY_COUPON', 'API', '三方券运营接口', NULL, NULL,
 'PATCH', '/api/admin-config/marketing/third-party-coupon*/**', NULL, 387, FALSE, 'ENABLED',
 '三方券模板和批次运营动作接口', 'system', 'system'),
('API_ADMIN_MARKETING_THIRD_PARTY_COUPON_EXPORT', 'MARKETING_THIRD_PARTY_COUPON', 'API', '三方券导出接口', NULL, NULL,
 'POST', '/api/admin-config/marketing/third-party-coupon*/**/export', NULL, 386, FALSE, 'ENABLED',
 '三方券上传失败明细和码库存导出接口', 'system', 'system')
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
    'MARKETING_THIRD_PARTY_COUPON',
    'MARKETING_THIRD_PARTY_COUPON_EDIT',
    'MARKETING_THIRD_PARTY_COUPON_BATCH',
    'API_ADMIN_MARKETING_THIRD_PARTY_COUPON_READ',
    'API_ADMIN_MARKETING_THIRD_PARTY_COUPON_WRITE',
    'API_ADMIN_MARKETING_THIRD_PARTY_COUPON_OPERATION',
    'API_ADMIN_MARKETING_THIRD_PARTY_COUPON_EXPORT'
 )
ON CONFLICT (role_code, permission_code) DO NOTHING;
