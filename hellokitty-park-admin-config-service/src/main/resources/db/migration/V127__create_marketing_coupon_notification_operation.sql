CREATE TABLE IF NOT EXISTS admin_marketing_coupon_notification_operation (
    idempotency_key VARCHAR(160) PRIMARY KEY,
    request_fingerprint VARCHAR(64) NOT NULL,
    member_no VARCHAR(64) NOT NULL,
    coupon_template_id VARCHAR(96) NOT NULL,
    coupon_task_no VARCHAR(96) NOT NULL DEFAULT '',
    coupon_no VARCHAR(96) NOT NULL DEFAULT '',
    coupon_issued_at TIMESTAMPTZ,
    coupon_expired_at TIMESTAMPTZ,
    coupon_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    message_status VARCHAR(32) NOT NULL DEFAULT 'NOT_ATTEMPTED',
    message_id VARCHAR(128) NOT NULL DEFAULT '',
    message_error_code VARCHAR(96) NOT NULL DEFAULT '',
    message_error_message VARCHAR(512) NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_marketing_coupon_notification_coupon_status
        CHECK (coupon_status IN ('PENDING', 'ISSUED', 'FAILED')),
    CONSTRAINT ck_admin_marketing_coupon_notification_message_status
        CHECK (message_status IN ('NOT_ATTEMPTED', 'SENT', 'FAILED', 'IN_PROGRESS', 'UNKNOWN'))
);

CREATE INDEX IF NOT EXISTS idx_admin_marketing_coupon_notification_member_created
    ON admin_marketing_coupon_notification_operation (member_no, created_at DESC);

COMMENT ON TABLE admin_marketing_coupon_notification_operation IS
    '单会员发券并发送订阅消息的幂等操作台账；不保存 OpenID 或消息字段明文';
COMMENT ON COLUMN admin_marketing_coupon_notification_operation.idempotency_key IS
    '调用方提供的幂等键，限定同一参数请求只发放一次优惠券';
COMMENT ON COLUMN admin_marketing_coupon_notification_operation.request_fingerprint IS
    'memberNo、券模板、订阅字段和跳转参数的 SHA-256 指纹，用于拒绝同 key 异参重放';
COMMENT ON COLUMN admin_marketing_coupon_notification_operation.coupon_expired_at IS
    '从实际 CRM 券实例 valid_end_at 回读，供订阅消息截止时间字段使用';
COMMENT ON COLUMN admin_marketing_coupon_notification_operation.message_status IS
    '通知结果：NOT_ATTEMPTED/SENT/FAILED/IN_PROGRESS/UNKNOWN';
