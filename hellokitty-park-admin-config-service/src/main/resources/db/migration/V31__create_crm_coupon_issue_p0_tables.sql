CREATE TABLE IF NOT EXISTS crm_member_coupon_instance (
    id BIGSERIAL PRIMARY KEY,
    coupon_instance_no VARCHAR(96) NOT NULL,
    idempotency_key VARCHAR(160) NOT NULL,
    source_task_no VARCHAR(96) NOT NULL DEFAULT '',
    source_recipient_no VARCHAR(96) NOT NULL DEFAULT '',
    member_no VARCHAR(64) NOT NULL,
    template_no VARCHAR(96) NOT NULL,
    coupon_code VARCHAR(160) NOT NULL DEFAULT '',
    scene_type VARCHAR(32) NOT NULL DEFAULT 'ALL',
    issue_channel VARCHAR(32) NOT NULL DEFAULT 'CRM_TASK',
    coupon_status VARCHAR(32) NOT NULL DEFAULT 'AVAILABLE',
    valid_start_at TIMESTAMPTZ,
    valid_end_at TIMESTAMPTZ,
    issued_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    locked_at TIMESTAMPTZ,
    used_at TIMESTAMPTZ,
    expired_at TIMESTAMPTZ,
    voided_at TIMESTAMPTZ,
    lock_order_no VARCHAR(96) NOT NULL DEFAULT '',
    used_order_no VARCHAR(96) NOT NULL DEFAULT '',
    extra_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_crm_member_coupon_instance_status CHECK (
        coupon_status IN ('AVAILABLE', 'LOCKED', 'USED', 'EXPIRED', 'VOIDED')
    ),
    CONSTRAINT ck_crm_member_coupon_instance_valid_time CHECK (
        valid_end_at IS NULL OR valid_start_at IS NULL OR valid_end_at > valid_start_at
    )
);

COMMENT ON TABLE crm_member_coupon_instance IS 'CRM 会员券实例主事实表，承接 CRM 发券结果，不直接复用 promotion_member_coupon';
COMMENT ON COLUMN crm_member_coupon_instance.coupon_instance_no IS 'CRM 券实例编号，全局唯一';
COMMENT ON COLUMN crm_member_coupon_instance.idempotency_key IS '券实例幂等键，通常由任务、收件人和模板生成';
COMMENT ON COLUMN crm_member_coupon_instance.source_task_no IS '来源 CRM 发券任务编号';
COMMENT ON COLUMN crm_member_coupon_instance.source_recipient_no IS '来源 CRM 发券收件人编号';
COMMENT ON COLUMN crm_member_coupon_instance.member_no IS '会员编号';
COMMENT ON COLUMN crm_member_coupon_instance.template_no IS '优惠券模板编号';
COMMENT ON COLUMN crm_member_coupon_instance.coupon_code IS '核销券码或外部券码，未生成时为空字符串';
COMMENT ON COLUMN crm_member_coupon_instance.scene_type IS '适用场景：TICKET/MALL/DINING/HOTEL/ALL 等';
COMMENT ON COLUMN crm_member_coupon_instance.issue_channel IS '发券渠道：CRM_TASK/API/AUTO/MANUAL 等';
COMMENT ON COLUMN crm_member_coupon_instance.coupon_status IS '券状态：AVAILABLE 可用，LOCKED 锁定，USED 已用，EXPIRED 过期，VOIDED 作废';
COMMENT ON COLUMN crm_member_coupon_instance.extra_payload IS '券扩展快照 JSON，禁止写入明文手机号';

CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_coupon_instance_no
    ON crm_member_coupon_instance (coupon_instance_no);

CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_coupon_instance_idempotency
    ON crm_member_coupon_instance (idempotency_key);

CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_coupon_instance_task_recipient_tpl
    ON crm_member_coupon_instance (source_task_no, source_recipient_no, template_no)
    WHERE source_task_no <> '' AND source_recipient_no <> '' AND deleted = FALSE;

CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_coupon_instance_coupon_code
    ON crm_member_coupon_instance (coupon_code)
    WHERE coupon_code <> '' AND deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_crm_coupon_instance_member_status
    ON crm_member_coupon_instance (member_no, coupon_status, valid_end_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_crm_coupon_instance_template_status
    ON crm_member_coupon_instance (template_no, coupon_status, issued_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_crm_coupon_instance_task_status
    ON crm_member_coupon_instance (source_task_no, coupon_status, issued_at DESC)
    WHERE source_task_no <> '' AND deleted = FALSE;

CREATE TABLE IF NOT EXISTS crm_coupon_issue_task (
    id BIGSERIAL PRIMARY KEY,
    task_no VARCHAR(96) NOT NULL,
    task_name VARCHAR(160) NOT NULL,
    issue_type VARCHAR(32) NOT NULL DEFAULT 'IMPORT',
    target_scope VARCHAR(32) NOT NULL DEFAULT 'IMPORT',
    task_status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    template_no VARCHAR(96) NOT NULL,
    issue_channel VARCHAR(32) NOT NULL DEFAULT 'CRM_TASK',
    shard_count INTEGER NOT NULL DEFAULT 0,
    shard_size INTEGER NOT NULL DEFAULT 10000,
    total_recipient_count BIGINT NOT NULL DEFAULT 0,
    pending_count BIGINT NOT NULL DEFAULT 0,
    processing_count BIGINT NOT NULL DEFAULT 0,
    success_count BIGINT NOT NULL DEFAULT 0,
    failed_count BIGINT NOT NULL DEFAULT 0,
    skipped_count BIGINT NOT NULL DEFAULT 0,
    issued_coupon_count BIGINT NOT NULL DEFAULT 0,
    retry_limit INTEGER NOT NULL DEFAULT 3,
    lease_timeout_seconds INTEGER NOT NULL DEFAULT 300,
    scheduled_at TIMESTAMPTZ,
    started_at TIMESTAMPTZ,
    paused_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    last_error_code VARCHAR(96) NOT NULL DEFAULT '',
    last_error_message VARCHAR(1024) NOT NULL DEFAULT '',
    source_file_no VARCHAR(128) NOT NULL DEFAULT '',
    source_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    extra_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_crm_coupon_issue_task_type CHECK (
        issue_type IN ('IMPORT', 'SEGMENT', 'MANUAL', 'API', 'AUTO')
    ),
    CONSTRAINT ck_crm_coupon_issue_task_scope CHECK (
        target_scope IN ('IMPORT', 'SEGMENT', 'MEMBER', 'ALL')
    ),
    CONSTRAINT ck_crm_coupon_issue_task_status CHECK (
        task_status IN ('DRAFT', 'READY', 'RUNNING', 'PAUSED', 'COMPLETED', 'FAILED', 'CANCELED')
    ),
    CONSTRAINT ck_crm_coupon_issue_task_counter CHECK (
        shard_count >= 0
        AND shard_size > 0
        AND total_recipient_count >= 0
        AND pending_count >= 0
        AND processing_count >= 0
        AND success_count >= 0
        AND failed_count >= 0
        AND skipped_count >= 0
        AND issued_coupon_count >= 0
        AND retry_limit >= 0
        AND lease_timeout_seconds > 0
    )
);

COMMENT ON TABLE crm_coupon_issue_task IS 'CRM 发券任务表，承载 1000w 级批量发券任务元数据和汇总计数';
COMMENT ON COLUMN crm_coupon_issue_task.task_no IS 'CRM 发券任务编号，全局唯一';
COMMENT ON COLUMN crm_coupon_issue_task.issue_type IS '发券方式：IMPORT 导入，SEGMENT 分群，MANUAL 手工，API 接口，AUTO 自动';
COMMENT ON COLUMN crm_coupon_issue_task.target_scope IS '目标范围：IMPORT 导入，SEGMENT 分群，MEMBER 指定会员，ALL 全量';
COMMENT ON COLUMN crm_coupon_issue_task.task_status IS '任务状态：DRAFT/READY/RUNNING/PAUSED/COMPLETED/FAILED/CANCELED';
COMMENT ON COLUMN crm_coupon_issue_task.shard_count IS '任务分片数量';
COMMENT ON COLUMN crm_coupon_issue_task.shard_size IS '每个分片建议收件人数，默认 10000';
COMMENT ON COLUMN crm_coupon_issue_task.total_recipient_count IS '任务收件人总数';
COMMENT ON COLUMN crm_coupon_issue_task.issued_coupon_count IS '已创建 CRM 券实例数量';
COMMENT ON COLUMN crm_coupon_issue_task.retry_limit IS '收件人默认最大重试次数';
COMMENT ON COLUMN crm_coupon_issue_task.lease_timeout_seconds IS '分片租约超时时间，单位秒';
COMMENT ON COLUMN crm_coupon_issue_task.source_snapshot IS '导入文件、人群规则或自动化规则快照，禁止写入明文手机号';

CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_coupon_issue_task_no
    ON crm_coupon_issue_task (task_no);

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_task_status
    ON crm_coupon_issue_task (task_status, scheduled_at, updated_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_task_template
    ON crm_coupon_issue_task (template_no, created_at DESC)
    WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS crm_coupon_issue_shard (
    id BIGSERIAL PRIMARY KEY,
    task_no VARCHAR(96) NOT NULL,
    shard_index INTEGER NOT NULL,
    recipient_seq_start BIGINT NOT NULL,
    recipient_seq_end BIGINT NOT NULL,
    shard_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    lease_owner VARCHAR(128) NOT NULL DEFAULT '',
    lease_token VARCHAR(128) NOT NULL DEFAULT '',
    leased_at TIMESTAMPTZ,
    lease_expires_at TIMESTAMPTZ,
    heartbeat_at TIMESTAMPTZ,
    retry_count INTEGER NOT NULL DEFAULT 0,
    max_retry_count INTEGER NOT NULL DEFAULT 3,
    total_recipient_count BIGINT NOT NULL DEFAULT 0,
    pending_count BIGINT NOT NULL DEFAULT 0,
    processing_count BIGINT NOT NULL DEFAULT 0,
    success_count BIGINT NOT NULL DEFAULT 0,
    failed_count BIGINT NOT NULL DEFAULT 0,
    skipped_count BIGINT NOT NULL DEFAULT 0,
    last_error_code VARCHAR(96) NOT NULL DEFAULT '',
    last_error_message VARCHAR(1024) NOT NULL DEFAULT '',
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_crm_coupon_issue_shard_status CHECK (
        shard_status IN ('PENDING', 'LEASED', 'RUNNING', 'COMPLETED', 'FAILED', 'CANCELED')
    ),
    CONSTRAINT ck_crm_coupon_issue_shard_range CHECK (
        shard_index >= 0
        AND recipient_seq_start > 0
        AND recipient_seq_end >= recipient_seq_start
    ),
    CONSTRAINT ck_crm_coupon_issue_shard_counter CHECK (
        retry_count >= 0
        AND max_retry_count >= 0
        AND total_recipient_count >= 0
        AND pending_count >= 0
        AND processing_count >= 0
        AND success_count >= 0
        AND failed_count >= 0
        AND skipped_count >= 0
    )
);

COMMENT ON TABLE crm_coupon_issue_shard IS 'CRM 发券任务分片表，记录 1000w 级收件人分片范围、租约和分片计数';
COMMENT ON COLUMN crm_coupon_issue_shard.task_no IS 'CRM 发券任务编号';
COMMENT ON COLUMN crm_coupon_issue_shard.shard_index IS '任务内分片序号，从 0 开始';
COMMENT ON COLUMN crm_coupon_issue_shard.recipient_seq_start IS '分片收件人序号起点，闭区间';
COMMENT ON COLUMN crm_coupon_issue_shard.recipient_seq_end IS '分片收件人序号终点，闭区间';
COMMENT ON COLUMN crm_coupon_issue_shard.shard_status IS '分片状态：PENDING/LEASED/RUNNING/COMPLETED/FAILED/CANCELED';
COMMENT ON COLUMN crm_coupon_issue_shard.lease_owner IS '当前租约持有 worker';
COMMENT ON COLUMN crm_coupon_issue_shard.lease_token IS '租约令牌，用于续租和完成时防并发覆盖';
COMMENT ON COLUMN crm_coupon_issue_shard.lease_expires_at IS '租约过期时间，过期后可被其他 worker 抢占';

CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_coupon_issue_shard_task_index
    ON crm_coupon_issue_shard (task_no, shard_index);

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_shard_task_status
    ON crm_coupon_issue_shard (task_no, shard_status, shard_index);

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_shard_lease
    ON crm_coupon_issue_shard (shard_status, lease_expires_at, task_no, shard_index)
    WHERE shard_status IN ('PENDING', 'LEASED', 'RUNNING');

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_shard_owner
    ON crm_coupon_issue_shard (lease_owner, lease_expires_at)
    WHERE lease_owner <> '';

CREATE TABLE IF NOT EXISTS crm_coupon_issue_recipient (
    id BIGSERIAL PRIMARY KEY,
    recipient_no VARCHAR(96) NOT NULL,
    task_no VARCHAR(96) NOT NULL,
    shard_index INTEGER NOT NULL,
    recipient_seq BIGINT NOT NULL,
    member_no VARCHAR(64) NOT NULL DEFAULT '',
    phone_hash VARCHAR(160) NOT NULL DEFAULT '',
    masked_phone VARCHAR(32) NOT NULL DEFAULT '',
    template_no VARCHAR(96) NOT NULL,
    idempotency_key VARCHAR(160) NOT NULL,
    recipient_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    coupon_instance_no VARCHAR(96) NOT NULL DEFAULT '',
    retry_count INTEGER NOT NULL DEFAULT 0,
    max_retry_count INTEGER NOT NULL DEFAULT 3,
    last_error_code VARCHAR(96) NOT NULL DEFAULT '',
    last_error_message VARCHAR(1024) NOT NULL DEFAULT '',
    next_retry_at TIMESTAMPTZ,
    last_attempt_at TIMESTAMPTZ,
    issued_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_crm_coupon_issue_recipient_status CHECK (
        recipient_status IN ('PENDING', 'PROCESSING', 'SUCCESS', 'FAILED', 'SKIPPED', 'CANCELED')
    ),
    CONSTRAINT ck_crm_coupon_issue_recipient_seq CHECK (
        shard_index >= 0 AND recipient_seq > 0
    ),
    CONSTRAINT ck_crm_coupon_issue_recipient_retry CHECK (
        retry_count >= 0 AND max_retry_count >= 0
    )
);

COMMENT ON TABLE crm_coupon_issue_recipient IS 'CRM 发券收件人表，按任务和分片承载 1000w 级发券明细';
COMMENT ON COLUMN crm_coupon_issue_recipient.recipient_no IS 'CRM 发券收件人编号，全局唯一';
COMMENT ON COLUMN crm_coupon_issue_recipient.task_no IS 'CRM 发券任务编号';
COMMENT ON COLUMN crm_coupon_issue_recipient.shard_index IS '任务内分片序号';
COMMENT ON COLUMN crm_coupon_issue_recipient.recipient_seq IS '任务内收件人序号，用于分片范围和顺序扫描';
COMMENT ON COLUMN crm_coupon_issue_recipient.member_no IS '会员编号，无法匹配会员时为空字符串';
COMMENT ON COLUMN crm_coupon_issue_recipient.phone_hash IS '手机号哈希值，不记录明文手机号';
COMMENT ON COLUMN crm_coupon_issue_recipient.masked_phone IS '脱敏手机号，例如 138****1234';
COMMENT ON COLUMN crm_coupon_issue_recipient.idempotency_key IS '收件人发券幂等键';
COMMENT ON COLUMN crm_coupon_issue_recipient.recipient_status IS '收件人状态：PENDING/PROCESSING/SUCCESS/FAILED/SKIPPED/CANCELED';
COMMENT ON COLUMN crm_coupon_issue_recipient.coupon_instance_no IS '成功发券后关联的 CRM 券实例编号';
COMMENT ON COLUMN crm_coupon_issue_recipient.next_retry_at IS '下一次可重试时间';
COMMENT ON COLUMN crm_coupon_issue_recipient.metadata IS '脱敏扩展数据 JSON，禁止写入明文手机号';

CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_coupon_issue_recipient_no
    ON crm_coupon_issue_recipient (recipient_no);

CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_coupon_issue_recipient_task_seq
    ON crm_coupon_issue_recipient (task_no, recipient_seq);

CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_coupon_issue_recipient_idempotency
    ON crm_coupon_issue_recipient (idempotency_key);

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_recipient_task_status
    ON crm_coupon_issue_recipient (task_no, recipient_status, shard_index, id);

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_recipient_shard_status
    ON crm_coupon_issue_recipient (task_no, shard_index, recipient_status, id);

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_recipient_retry
    ON crm_coupon_issue_recipient (recipient_status, next_retry_at, task_no, shard_index)
    WHERE recipient_status = 'FAILED';

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_recipient_member
    ON crm_coupon_issue_recipient (member_no, created_at DESC)
    WHERE member_no <> '';

CREATE TABLE IF NOT EXISTS crm_coupon_issue_flow_log (
    id BIGSERIAL PRIMARY KEY,
    flow_no VARCHAR(96) NOT NULL,
    task_no VARCHAR(96) NOT NULL,
    shard_index INTEGER,
    recipient_no VARCHAR(96) NOT NULL DEFAULT '',
    coupon_instance_no VARCHAR(96) NOT NULL DEFAULT '',
    flow_type VARCHAR(32) NOT NULL,
    action VARCHAR(64) NOT NULL,
    from_status VARCHAR(32) NOT NULL DEFAULT '',
    to_status VARCHAR(32) NOT NULL DEFAULT '',
    result VARCHAR(32) NOT NULL DEFAULT 'SUCCESS',
    error_code VARCHAR(96) NOT NULL DEFAULT '',
    error_message VARCHAR(1024) NOT NULL DEFAULT '',
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    worker_id VARCHAR(128) NOT NULL DEFAULT '',
    request_id VARCHAR(128) NOT NULL DEFAULT '',
    trace_id VARCHAR(128) NOT NULL DEFAULT '',
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_crm_coupon_issue_flow_type CHECK (
        flow_type IN ('TASK', 'SHARD', 'RECIPIENT', 'INSTANCE')
    ),
    CONSTRAINT ck_crm_coupon_issue_flow_result CHECK (
        result IN ('SUCCESS', 'FAILED', 'SKIPPED')
    )
);

COMMENT ON TABLE crm_coupon_issue_flow_log IS 'CRM 发券流程流水表，记录任务、分片、收件人和券实例状态流转';
COMMENT ON COLUMN crm_coupon_issue_flow_log.flow_no IS '流程流水编号，全局唯一';
COMMENT ON COLUMN crm_coupon_issue_flow_log.task_no IS 'CRM 发券任务编号';
COMMENT ON COLUMN crm_coupon_issue_flow_log.shard_index IS '任务内分片序号';
COMMENT ON COLUMN crm_coupon_issue_flow_log.recipient_no IS 'CRM 发券收件人编号';
COMMENT ON COLUMN crm_coupon_issue_flow_log.coupon_instance_no IS 'CRM 券实例编号';
COMMENT ON COLUMN crm_coupon_issue_flow_log.flow_type IS '流水类型：TASK/SHARD/RECIPIENT/INSTANCE';
COMMENT ON COLUMN crm_coupon_issue_flow_log.action IS '业务动作，例如 CREATE_TASK、LEASE_SHARD、ISSUE_COUPON';
COMMENT ON COLUMN crm_coupon_issue_flow_log.from_status IS '流转前状态';
COMMENT ON COLUMN crm_coupon_issue_flow_log.to_status IS '流转后状态';
COMMENT ON COLUMN crm_coupon_issue_flow_log.result IS '动作结果：SUCCESS/FAILED/SKIPPED';
COMMENT ON COLUMN crm_coupon_issue_flow_log.payload IS '脱敏流水上下文 JSON，禁止写入明文手机号';

CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_coupon_issue_flow_no
    ON crm_coupon_issue_flow_log (flow_no);

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_flow_task_time
    ON crm_coupon_issue_flow_log (task_no, created_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_flow_recipient_time
    ON crm_coupon_issue_flow_log (recipient_no, created_at DESC)
    WHERE recipient_no <> '';

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_flow_coupon_time
    ON crm_coupon_issue_flow_log (coupon_instance_no, created_at DESC)
    WHERE coupon_instance_no <> '';

CREATE INDEX IF NOT EXISTS idx_crm_coupon_issue_flow_trace
    ON crm_coupon_issue_flow_log (trace_id, created_at DESC)
    WHERE trace_id <> '';
