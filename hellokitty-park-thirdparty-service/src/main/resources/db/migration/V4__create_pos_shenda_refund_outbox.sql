CREATE TABLE IF NOT EXISTS thirdparty_pos_shenda_refund_task (
    order_id VARCHAR(128) PRIMARY KEY,
    original_bill_no VARCHAR(128) NOT NULL,
    refund_bill_no VARCHAR(128) NOT NULL,
    canonical_request_hash VARCHAR(128) NOT NULL,
    return_id VARCHAR(64) NOT NULL,
    payload_hash VARCHAR(128) NOT NULL,
    context_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    request_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    stage VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    task_status VARCHAR(16) NOT NULL DEFAULT 'READY',
    retry_count INTEGER NOT NULL DEFAULT 0,
    max_retry_count INTEGER NOT NULL DEFAULT 8,
    next_retry_at TIMESTAMPTZ,
    lease_owner VARCHAR(128),
    lease_token VARCHAR(256),
    lease_until TIMESTAMPTZ,
    last_error_code VARCHAR(64),
    last_error_message VARCHAR(512),
    manual_retry_count INTEGER NOT NULL DEFAULT 0,
    last_reopened_by VARCHAR(128),
    last_reopened_reason VARCHAR(512),
    last_reopened_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_thirdparty_pos_shenda_refund_bill UNIQUE (refund_bill_no),
    CONSTRAINT uk_thirdparty_pos_shenda_refund_request UNIQUE (canonical_request_hash),
    CONSTRAINT uk_thirdparty_pos_shenda_refund_return UNIQUE (return_id),
    CONSTRAINT ck_thirdparty_pos_shenda_refund_stage CHECK (
        stage IN ('PENDING', 'PENDING_COMPENSATION', 'SHENDA_CONFIRMED', 'COUPON_RETURNED', 'COMPLETED')
    ),
    CONSTRAINT ck_thirdparty_pos_shenda_refund_status CHECK (
        task_status IN ('READY', 'FAILED', 'COMPLETED')
    ),
    CONSTRAINT ck_thirdparty_pos_shenda_refund_retry CHECK (
        retry_count >= 0
        AND max_retry_count > 0
        AND retry_count <= max_retry_count
        AND manual_retry_count >= 0
    ),
    CONSTRAINT ck_thirdparty_pos_shenda_refund_lease CHECK (
        (lease_owner IS NULL AND lease_token IS NULL AND lease_until IS NULL)
        OR (lease_owner IS NOT NULL AND lease_token IS NOT NULL AND lease_until IS NOT NULL)
    ),
    CONSTRAINT ck_thirdparty_pos_shenda_refund_terminal CHECK (
        (stage = 'COMPLETED' AND task_status = 'COMPLETED' AND completed_at IS NOT NULL)
        OR (stage <> 'COMPLETED' AND task_status <> 'COMPLETED' AND completed_at IS NULL)
    )
);

COMMENT ON TABLE thirdparty_pos_shenda_refund_task IS 'POS 礼品券深大退单补偿任务，使用数据库租约保证多实例下同一原单只由一个执行者处理。';
COMMENT ON COLUMN thirdparty_pos_shenda_refund_task.order_id IS 'POS 原订单号，同一原单只允许第一份补偿任务。';
COMMENT ON COLUMN thirdparty_pos_shenda_refund_task.refund_bill_no IS '提交深大的确定性退单号。';
COMMENT ON COLUMN thirdparty_pos_shenda_refund_task.canonical_request_hash IS '跨新旧 POS 退款入口统一的幂等请求摘要。';
COMMENT ON COLUMN thirdparty_pos_shenda_refund_task.context_payload IS '本地续跑上下文，包含 productInfo、returnResponse、couponNos、sourceReturnBillNo。';
COMMENT ON COLUMN thirdparty_pos_shenda_refund_task.request_payload IS '提交深大的完整退单请求快照。';
COMMENT ON COLUMN thirdparty_pos_shenda_refund_task.stage IS '单调业务阶段：待深大、深大待补偿、深大已确认、券已退回、完成。';
COMMENT ON COLUMN thirdparty_pos_shenda_refund_task.task_status IS '任务执行状态：READY 可执行、FAILED 达到上限待人工、COMPLETED 已完成。';
COMMENT ON COLUMN thirdparty_pos_shenda_refund_task.retry_count IS '已经明确失败并释放租约的次数；进程崩溃不消耗重试次数。';
COMMENT ON COLUMN thirdparty_pos_shenda_refund_task.lease_token IS '每次 claim 生成的唯一令牌，状态推进和完成必须持有该令牌。';
COMMENT ON COLUMN thirdparty_pos_shenda_refund_task.last_reopened_by IS 'FAILED 任务被人工或新 POS 明确重开时的操作者。';

CREATE INDEX IF NOT EXISTS idx_thirdparty_pos_shenda_refund_due
    ON thirdparty_pos_shenda_refund_task (next_retry_at, created_at, order_id)
    WHERE task_status = 'READY' AND stage <> 'COMPLETED';

CREATE INDEX IF NOT EXISTS idx_thirdparty_pos_shenda_refund_failed
    ON thirdparty_pos_shenda_refund_task (updated_at DESC, order_id)
    WHERE task_status = 'FAILED';

CREATE INDEX IF NOT EXISTS idx_thirdparty_pos_shenda_refund_lease
    ON thirdparty_pos_shenda_refund_task (lease_until, order_id)
    WHERE lease_until IS NOT NULL;
