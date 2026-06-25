CREATE TABLE IF NOT EXISTS admin_order_risk (
    id BIGSERIAL PRIMARY KEY,
    risk_id VARCHAR(96) NOT NULL,
    order_no VARCHAR(64) NOT NULL,
    business_type VARCHAR(32) NOT NULL,
    risk_level VARCHAR(32) NOT NULL DEFAULT 'medium',
    risk_status VARCHAR(32) NOT NULL DEFAULT 'pending',
    risk_title VARCHAR(160) NOT NULL,
    risk_reason VARCHAR(1024) NOT NULL DEFAULT '',
    member_text VARCHAR(160) NOT NULL DEFAULT '',
    amount_cent BIGINT NOT NULL DEFAULT 0,
    order_created_at TIMESTAMPTZ,
    processor VARCHAR(128) NOT NULL DEFAULT '',
    handle_remark VARCHAR(1024) NOT NULL DEFAULT '',
    handled_at TIMESTAMPTZ,
    risk_source VARCHAR(64) NOT NULL DEFAULT '',
    risk_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_order_risk_risk_id UNIQUE (risk_id),
    CONSTRAINT ck_admin_order_risk_business CHECK (business_type IN ('ticket', 'mall', 'hotel', 'dining')),
    CONSTRAINT ck_admin_order_risk_level CHECK (risk_level IN ('low', 'medium', 'high')),
    CONSTRAINT ck_admin_order_risk_status CHECK (risk_status IN ('pending', 'processing', 'resolved', 'ignored')),
    CONSTRAINT ck_admin_order_risk_amount CHECK (amount_cent >= 0)
);

COMMENT ON TABLE admin_order_risk IS '后台订单中心风险记录表，支撑财务风控风险列表和风险处理';
COMMENT ON COLUMN admin_order_risk.id IS '自增主键';
COMMENT ON COLUMN admin_order_risk.risk_id IS '风险记录业务 ID，对应前端 riskId';
COMMENT ON COLUMN admin_order_risk.order_no IS '订单号';
COMMENT ON COLUMN admin_order_risk.business_type IS '订单业态：ticket/mall/hotel/dining';
COMMENT ON COLUMN admin_order_risk.risk_level IS '风险等级：low/medium/high';
COMMENT ON COLUMN admin_order_risk.risk_status IS '风险处理状态：pending/processing/resolved/ignored';
COMMENT ON COLUMN admin_order_risk.risk_title IS '风险标题';
COMMENT ON COLUMN admin_order_risk.risk_reason IS '风险原因';
COMMENT ON COLUMN admin_order_risk.member_text IS '会员脱敏展示文本，禁止写入 openId/userId/明文手机号等内部身份';
COMMENT ON COLUMN admin_order_risk.amount_cent IS '风险关联金额，单位分';
COMMENT ON COLUMN admin_order_risk.order_created_at IS '风险关联订单创建时间，用于 startAt/endAt 时间范围过滤';
COMMENT ON COLUMN admin_order_risk.processor IS '当前处理人展示名';
COMMENT ON COLUMN admin_order_risk.handle_remark IS '处理说明';
COMMENT ON COLUMN admin_order_risk.handled_at IS '最近处理时间';
COMMENT ON COLUMN admin_order_risk.risk_source IS '风险来源，如 rule/manual/payment/thirdparty';
COMMENT ON COLUMN admin_order_risk.risk_payload IS '风险扩展快照 JSON，禁止写入明文隐私身份';
COMMENT ON COLUMN admin_order_risk.created_by IS '创建人账号';
COMMENT ON COLUMN admin_order_risk.updated_by IS '更新人账号';
COMMENT ON COLUMN admin_order_risk.created_at IS '创建时间，对应前端 createdAt';
COMMENT ON COLUMN admin_order_risk.updated_at IS '更新时间，对应前端 updatedAt';
COMMENT ON COLUMN admin_order_risk.deleted IS '逻辑删除标记';
COMMENT ON COLUMN admin_order_risk.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_admin_order_risk_order
    ON admin_order_risk (order_no, updated_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_order_risk_filter
    ON admin_order_risk (business_type, risk_status, risk_level, order_created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_order_risk_time_range
    ON admin_order_risk (order_created_at, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_order_risk_processor
    ON admin_order_risk (processor, updated_at DESC)
    WHERE processor <> '' AND deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_order_export_task (
    id BIGSERIAL PRIMARY KEY,
    task_id VARCHAR(96) NOT NULL,
    task_name VARCHAR(160) NOT NULL,
    export_type VARCHAR(32) NOT NULL DEFAULT 'reconciliation',
    export_format VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'queued',
    time_range_start_at TIMESTAMPTZ NOT NULL,
    time_range_end_at TIMESTAMPTZ NOT NULL,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    download_url VARCHAR(1024),
    file_path VARCHAR(1024),
    failure_reason VARCHAR(1024),
    filters_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    columns_snapshot JSONB NOT NULL DEFAULT '[]'::jsonb,
    started_at TIMESTAMPTZ,
    finished_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_order_export_task_id UNIQUE (task_id),
    CONSTRAINT ck_admin_order_export_type CHECK (export_type IN ('reconciliation', 'orders')),
    CONSTRAINT ck_admin_order_export_format CHECK (export_format IN ('xlsx', 'csv')),
    CONSTRAINT ck_admin_order_export_status CHECK (status IN ('queued', 'processing', 'finished', 'failed')),
    CONSTRAINT ck_admin_order_export_time_range CHECK (time_range_end_at > time_range_start_at)
);

COMMENT ON TABLE admin_order_export_task IS '后台订单对账导出任务表，支撑导出创建、列表和下载';
COMMENT ON COLUMN admin_order_export_task.id IS '自增主键';
COMMENT ON COLUMN admin_order_export_task.task_id IS '导出任务业务 ID，对应前端 taskId';
COMMENT ON COLUMN admin_order_export_task.task_name IS '导出任务名称';
COMMENT ON COLUMN admin_order_export_task.export_type IS '导出类型：reconciliation/orders';
COMMENT ON COLUMN admin_order_export_task.export_format IS '导出格式：xlsx/csv';
COMMENT ON COLUMN admin_order_export_task.status IS '任务状态：queued/processing/finished/failed';
COMMENT ON COLUMN admin_order_export_task.time_range_start_at IS '导出 filters.startAt 解析后的开始时间';
COMMENT ON COLUMN admin_order_export_task.time_range_end_at IS '导出 filters.endAt 解析后的结束时间';
COMMENT ON COLUMN admin_order_export_task.operator_name IS '创建导出任务的操作人展示名，对应前端 operator';
COMMENT ON COLUMN admin_order_export_task.download_url IS '导出文件下载地址，对应前端 downloadUrl';
COMMENT ON COLUMN admin_order_export_task.file_path IS '导出文件服务端存储路径，不直接暴露为下载 URL';
COMMENT ON COLUMN admin_order_export_task.failure_reason IS '任务失败原因';
COMMENT ON COLUMN admin_order_export_task.filters_snapshot IS '创建导出时的 nested filters 原始快照';
COMMENT ON COLUMN admin_order_export_task.columns_snapshot IS '创建导出时的 columns 原始快照';
COMMENT ON COLUMN admin_order_export_task.started_at IS '任务开始处理时间';
COMMENT ON COLUMN admin_order_export_task.finished_at IS '任务完成时间，对应前端 finishedAt';
COMMENT ON COLUMN admin_order_export_task.expires_at IS '下载链接或导出文件过期时间';
COMMENT ON COLUMN admin_order_export_task.created_by IS '创建人账号';
COMMENT ON COLUMN admin_order_export_task.updated_by IS '更新人账号';
COMMENT ON COLUMN admin_order_export_task.created_at IS '创建时间，对应前端 createdAt';
COMMENT ON COLUMN admin_order_export_task.updated_at IS '更新时间';
COMMENT ON COLUMN admin_order_export_task.deleted IS '逻辑删除标记';
COMMENT ON COLUMN admin_order_export_task.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_admin_order_export_task_status
    ON admin_order_export_task (status, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_order_export_task_time_range
    ON admin_order_export_task (time_range_start_at, time_range_end_at, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_order_export_task_operator
    ON admin_order_export_task (operator_name, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_order_export_task_filters
    ON admin_order_export_task USING GIN (filters_snapshot)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_ticket_instance (
    id BIGSERIAL PRIMARY KEY,
    ticket_no VARCHAR(128) NOT NULL,
    order_no VARCHAR(64) NOT NULL,
    order_item_id VARCHAR(96) NOT NULL DEFAULT '',
    product_id VARCHAR(96) NOT NULL DEFAULT '',
    product_code VARCHAR(96) NOT NULL DEFAULT '',
    product_name VARCHAR(160) NOT NULL,
    sku_id VARCHAR(128) NOT NULL DEFAULT '',
    sku_name VARCHAR(160) NOT NULL DEFAULT '',
    member_no VARCHAR(64) NOT NULL DEFAULT '',
    member_name_masked VARCHAR(128) NOT NULL DEFAULT '',
    holder_name_masked VARCHAR(128) NOT NULL DEFAULT '',
    holder_mobile_masked VARCHAR(32) NOT NULL DEFAULT '',
    holder_id_card_masked VARCHAR(64) NOT NULL DEFAULT '',
    traveler_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    visit_date DATE,
    valid_start_at TIMESTAMPTZ,
    valid_end_at TIMESTAMPTZ,
    status VARCHAR(32) NOT NULL DEFAULT 'unused',
    qr_code_payload TEXT,
    total_use_times INTEGER NOT NULL DEFAULT 1,
    remaining_use_times INTEGER NOT NULL DEFAULT 1,
    used_times INTEGER NOT NULL DEFAULT 0,
    refund_status VARCHAR(32) NOT NULL DEFAULT 'none',
    channel VARCHAR(32) NOT NULL DEFAULT 'miniProgram',
    verify_point VARCHAR(128) NOT NULL DEFAULT '',
    last_verified_at TIMESTAMPTZ,
    issued_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    voided_at TIMESTAMPTZ,
    refunded_at TIMESTAMPTZ,
    expired_at TIMESTAMPTZ,
    last_resend_at TIMESTAMPTZ,
    resend_count INTEGER NOT NULL DEFAULT 0,
    extra_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_admin_ticket_instance_no UNIQUE (ticket_no),
    CONSTRAINT ck_admin_ticket_instance_status CHECK (
        status IN ('unused', 'used', 'partiallyUsed', 'refunded', 'voided', 'expired')
    ),
    CONSTRAINT ck_admin_ticket_instance_refund CHECK (
        refund_status IN ('none', 'pending', 'processing', 'succeeded', 'failed')
    ),
    CONSTRAINT ck_admin_ticket_instance_channel CHECK (
        channel IN ('miniProgram', 'admin', 'wechat', 'ota', 'offline')
    ),
    CONSTRAINT ck_admin_ticket_instance_valid_time CHECK (
        valid_end_at IS NULL OR valid_start_at IS NULL OR valid_end_at >= valid_start_at
    ),
    CONSTRAINT ck_admin_ticket_instance_use_times CHECK (
        total_use_times >= 0
        AND remaining_use_times >= 0
        AND used_times >= 0
        AND remaining_use_times <= total_use_times
        AND used_times <= total_use_times
        AND resend_count >= 0
    )
);

COMMENT ON TABLE admin_ticket_instance IS '后台票码实例生命周期表，支撑票码列表、详情、作废和补发';
COMMENT ON COLUMN admin_ticket_instance.id IS '自增主键';
COMMENT ON COLUMN admin_ticket_instance.ticket_no IS '票码编号，全局唯一，对应前端 ticketNo';
COMMENT ON COLUMN admin_ticket_instance.order_no IS '订单号';
COMMENT ON COLUMN admin_ticket_instance.order_item_id IS '订单明细或行项目 ID';
COMMENT ON COLUMN admin_ticket_instance.product_id IS '前端商品 ID 字段，通常映射门票商品编码';
COMMENT ON COLUMN admin_ticket_instance.product_code IS '后端门票商品编码';
COMMENT ON COLUMN admin_ticket_instance.product_name IS '门票商品名称';
COMMENT ON COLUMN admin_ticket_instance.sku_id IS '票种 ID';
COMMENT ON COLUMN admin_ticket_instance.sku_name IS '票种名称';
COMMENT ON COLUMN admin_ticket_instance.member_no IS '会员编号，禁止写入 openId/userId/channelOpenId 等内部身份';
COMMENT ON COLUMN admin_ticket_instance.member_name_masked IS '会员姓名脱敏展示值';
COMMENT ON COLUMN admin_ticket_instance.holder_name_masked IS '持有人姓名脱敏展示值';
COMMENT ON COLUMN admin_ticket_instance.holder_mobile_masked IS '持有人手机号脱敏展示值';
COMMENT ON COLUMN admin_ticket_instance.holder_id_card_masked IS '持有人证件号脱敏展示值';
COMMENT ON COLUMN admin_ticket_instance.traveler_snapshot IS '实名游客脱敏快照 JSON，只允许存脱敏姓名、手机号、证件号等展示字段';
COMMENT ON COLUMN admin_ticket_instance.visit_date IS '游玩日期';
COMMENT ON COLUMN admin_ticket_instance.valid_start_at IS '票码有效期开始时间';
COMMENT ON COLUMN admin_ticket_instance.valid_end_at IS '票码有效期结束时间';
COMMENT ON COLUMN admin_ticket_instance.status IS '票码状态：unused/used/partiallyUsed/refunded/voided/expired';
COMMENT ON COLUMN admin_ticket_instance.qr_code_payload IS '二维码内容或换码 token，详情接口按权限返回';
COMMENT ON COLUMN admin_ticket_instance.total_use_times IS '总可用次数';
COMMENT ON COLUMN admin_ticket_instance.remaining_use_times IS '剩余可用次数';
COMMENT ON COLUMN admin_ticket_instance.used_times IS '已使用次数';
COMMENT ON COLUMN admin_ticket_instance.refund_status IS '退款状态：none/pending/processing/succeeded/failed';
COMMENT ON COLUMN admin_ticket_instance.channel IS '售卖渠道：miniProgram/admin/wechat/ota/offline';
COMMENT ON COLUMN admin_ticket_instance.verify_point IS '最近核销点';
COMMENT ON COLUMN admin_ticket_instance.last_verified_at IS '最近核销时间';
COMMENT ON COLUMN admin_ticket_instance.issued_at IS '票码发放时间';
COMMENT ON COLUMN admin_ticket_instance.voided_at IS '票码作废时间';
COMMENT ON COLUMN admin_ticket_instance.refunded_at IS '票码退款完成时间';
COMMENT ON COLUMN admin_ticket_instance.expired_at IS '票码过期时间';
COMMENT ON COLUMN admin_ticket_instance.last_resend_at IS '最近补发时间';
COMMENT ON COLUMN admin_ticket_instance.resend_count IS '补发次数';
COMMENT ON COLUMN admin_ticket_instance.extra_payload IS '票码扩展快照 JSON，禁止写入明文隐私身份';
COMMENT ON COLUMN admin_ticket_instance.created_by IS '创建人账号';
COMMENT ON COLUMN admin_ticket_instance.updated_by IS '更新人账号';
COMMENT ON COLUMN admin_ticket_instance.created_at IS '创建时间';
COMMENT ON COLUMN admin_ticket_instance.updated_at IS '更新时间，对应前端 updatedAt';
COMMENT ON COLUMN admin_ticket_instance.deleted IS '逻辑删除标记';
COMMENT ON COLUMN admin_ticket_instance.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_admin_ticket_instance_order
    ON admin_ticket_instance (order_no, updated_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_ticket_instance_product_status
    ON admin_ticket_instance (product_id, status, visit_date, updated_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_ticket_instance_status_time
    ON admin_ticket_instance (status, visit_date, valid_end_at, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_ticket_instance_member
    ON admin_ticket_instance (member_no, updated_at DESC)
    WHERE member_no <> '' AND deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_ticket_instance_valid_time
    ON admin_ticket_instance (valid_start_at, valid_end_at)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS admin_ticket_instance_operation_log (
    id BIGSERIAL PRIMARY KEY,
    log_id VARCHAR(96) NOT NULL,
    ticket_no VARCHAR(128) NOT NULL,
    order_no VARCHAR(64) NOT NULL DEFAULT '',
    operation_type VARCHAR(32) NOT NULL,
    operation_status VARCHAR(32) NOT NULL DEFAULT 'success',
    operator_type VARCHAR(32) NOT NULL DEFAULT 'system',
    operator_name VARCHAR(128) NOT NULL DEFAULT '',
    verify_point VARCHAR(128) NOT NULL DEFAULT '',
    before_status VARCHAR(32),
    after_status VARCHAR(32),
    reason VARCHAR(512) NOT NULL DEFAULT '',
    remark VARCHAR(1024) NOT NULL DEFAULT '',
    request_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    response_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    operated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_admin_ticket_instance_operation_log_id UNIQUE (log_id),
    CONSTRAINT fk_admin_ticket_instance_operation_ticket
        FOREIGN KEY (ticket_no) REFERENCES admin_ticket_instance (ticket_no) ON DELETE CASCADE,
    CONSTRAINT ck_admin_ticket_instance_operation_type CHECK (
        operation_type IN ('issue', 'verify', 'void', 'resend', 'refund', 'expire', 'statusChange', 'sync')
    ),
    CONSTRAINT ck_admin_ticket_instance_operation_status CHECK (
        operation_status IN ('success', 'failed', 'processing')
    ),
    CONSTRAINT ck_admin_ticket_instance_operator_type CHECK (
        operator_type IN ('system', 'member', 'admin', 'thirdparty', 'device')
    ),
    CONSTRAINT ck_admin_ticket_instance_before_status CHECK (
        before_status IS NULL
        OR before_status IN ('unused', 'used', 'partiallyUsed', 'refunded', 'voided', 'expired')
    ),
    CONSTRAINT ck_admin_ticket_instance_after_status CHECK (
        after_status IS NULL
        OR after_status IN ('unused', 'used', 'partiallyUsed', 'refunded', 'voided', 'expired')
    )
);

COMMENT ON TABLE admin_ticket_instance_operation_log IS '后台票码实例操作日志表，记录发放、核销、作废、补发、退款、过期和三方同步流水';
COMMENT ON COLUMN admin_ticket_instance_operation_log.id IS '自增主键';
COMMENT ON COLUMN admin_ticket_instance_operation_log.log_id IS '操作日志业务 ID';
COMMENT ON COLUMN admin_ticket_instance_operation_log.ticket_no IS '票码编号';
COMMENT ON COLUMN admin_ticket_instance_operation_log.order_no IS '订单号快照';
COMMENT ON COLUMN admin_ticket_instance_operation_log.operation_type IS '操作类型：issue/verify/void/resend/refund/expire/statusChange/sync';
COMMENT ON COLUMN admin_ticket_instance_operation_log.operation_status IS '操作状态：success/failed/processing';
COMMENT ON COLUMN admin_ticket_instance_operation_log.operator_type IS '操作人类型：system/member/admin/thirdparty/device';
COMMENT ON COLUMN admin_ticket_instance_operation_log.operator_name IS '操作人展示名';
COMMENT ON COLUMN admin_ticket_instance_operation_log.verify_point IS '核销点或操作点位';
COMMENT ON COLUMN admin_ticket_instance_operation_log.before_status IS '操作前票码状态';
COMMENT ON COLUMN admin_ticket_instance_operation_log.after_status IS '操作后票码状态';
COMMENT ON COLUMN admin_ticket_instance_operation_log.reason IS '作废、补发、退款或人工操作原因';
COMMENT ON COLUMN admin_ticket_instance_operation_log.remark IS '操作备注';
COMMENT ON COLUMN admin_ticket_instance_operation_log.request_snapshot IS '操作请求快照 JSON，禁止写入明文隐私身份';
COMMENT ON COLUMN admin_ticket_instance_operation_log.response_snapshot IS '三方或内部处理响应快照 JSON，禁止写入明文隐私身份';
COMMENT ON COLUMN admin_ticket_instance_operation_log.operated_at IS '操作发生时间';
COMMENT ON COLUMN admin_ticket_instance_operation_log.created_at IS '记录创建时间';

CREATE INDEX IF NOT EXISTS idx_admin_ticket_instance_operation_ticket
    ON admin_ticket_instance_operation_log (ticket_no, operated_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_admin_ticket_instance_operation_order
    ON admin_ticket_instance_operation_log (order_no, operated_at DESC)
    WHERE order_no <> '';

CREATE INDEX IF NOT EXISTS idx_admin_ticket_instance_operation_type
    ON admin_ticket_instance_operation_log (operation_type, operation_status, operated_at DESC);
