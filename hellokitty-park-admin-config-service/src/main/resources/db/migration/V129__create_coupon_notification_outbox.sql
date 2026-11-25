CREATE TABLE IF NOT EXISTS admin_marketing_coupon_notification_event (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(192) NOT NULL UNIQUE,
    coupon_no VARCHAR(96) NOT NULL,
    event_type VARCHAR(32) NOT NULL,
    target_expiry_date DATE,
    notification_status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMPTZ,
    sent_at TIMESTAMPTZ,
    message_id VARCHAR(128) NOT NULL DEFAULT '',
    error_code VARCHAR(96) NOT NULL DEFAULT '',
    error_message VARCHAR(512) NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_admin_coupon_notification_event_type
        CHECK (event_type IN ('COUPON_ISSUED', 'COUPON_EXPIRY_REMINDER')),
    CONSTRAINT ck_admin_coupon_notification_status
        CHECK (notification_status IN ('PENDING', 'QUEUED', 'SENT', 'FAILED', 'UNKNOWN', 'SKIPPED'))
);

CREATE INDEX IF NOT EXISTS idx_admin_coupon_notification_pending
    ON admin_marketing_coupon_notification_event (next_attempt_at, created_at)
    WHERE notification_status = 'PENDING';

CREATE INDEX IF NOT EXISTS idx_admin_coupon_notification_coupon
    ON admin_marketing_coupon_notification_event (coupon_no, event_type, created_at DESC);

COMMENT ON TABLE admin_marketing_coupon_notification_event IS
    '会员券订阅消息事务 outbox；券创建触发到账事件，XXL-JOB 写入到期提醒事件，再异步投递 RabbitMQ';
COMMENT ON COLUMN admin_marketing_coupon_notification_event.event_id IS
    '全局幂等事件编号；同一券同一到期日期只创建一次提醒';
COMMENT ON COLUMN admin_marketing_coupon_notification_event.coupon_no IS
    'CRM 会员券实例编号；消息队列只传事件编号，不传 OpenID 或模板内容';
COMMENT ON COLUMN admin_marketing_coupon_notification_event.target_expiry_date IS
    '到期提醒对应的东八区券到期自然日；券有效期变化后旧提醒会被跳过';

CREATE OR REPLACE FUNCTION enqueue_coupon_issued_notification_event()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.deleted = FALSE
       AND NEW.coupon_status = 'AVAILABLE'
       AND NEW.issued_at >= CURRENT_TIMESTAMP - INTERVAL '5 minutes' THEN
        INSERT INTO admin_marketing_coupon_notification_event (
            event_id,
            coupon_no,
            event_type,
            notification_status,
            next_attempt_at
        ) VALUES (
            'HKP-COUPON-ISSUED:' || NEW.coupon_instance_no,
            NEW.coupon_instance_no,
            'COUPON_ISSUED',
            'PENDING',
            CURRENT_TIMESTAMP
        )
        ON CONFLICT (event_id) DO NOTHING;
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_crm_coupon_issue_notification_event ON crm_member_coupon_instance;

CREATE TRIGGER trg_crm_coupon_issue_notification_event
AFTER INSERT ON crm_member_coupon_instance
FOR EACH ROW
EXECUTE FUNCTION enqueue_coupon_issued_notification_event();

COMMENT ON FUNCTION enqueue_coupon_issued_notification_event() IS
    '在券实例事务内记录到账通知 outbox 事件，避免漏掉不同服务创建的会员券';
