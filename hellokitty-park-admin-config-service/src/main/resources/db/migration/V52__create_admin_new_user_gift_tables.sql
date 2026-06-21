CREATE TABLE IF NOT EXISTS admin_marketing_new_user_gift_activity (
    id BIGSERIAL PRIMARY KEY,
    record_id VARCHAR(96) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    publish_status VARCHAR(32) NOT NULL DEFAULT 'draft',
    status VARCHAR(64),
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_admin_marketing_new_user_gift_activity_publish CHECK (publish_status IN ('draft', 'pendingReview', 'published', 'offline', 'archived'))
);

CREATE INDEX IF NOT EXISTS idx_admin_marketing_new_user_gift_activity_status
    ON admin_marketing_new_user_gift_activity (publish_status, status, updated_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_marketing_new_user_gift_activity_payload
    ON admin_marketing_new_user_gift_activity
    USING GIN (payload);

COMMENT ON TABLE admin_marketing_new_user_gift_activity IS '后台新人注册礼活动配置表';

CREATE TABLE IF NOT EXISTS admin_marketing_new_user_gift_record (
    id BIGSERIAL PRIMARY KEY,
    record_id VARCHAR(96) NOT NULL UNIQUE,
    activity_id VARCHAR(96) NOT NULL,
    member_no VARCHAR(64) NOT NULL,
    member_name VARCHAR(128) NOT NULL DEFAULT '',
    member_phone VARCHAR(32) NOT NULL DEFAULT '',
    trigger_scene VARCHAR(32) NOT NULL DEFAULT 'register',
    trigger_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    issue_status VARCHAR(32) NOT NULL DEFAULT 'pending',
    issue_message VARCHAR(255),
    coupon_nos JSONB NOT NULL DEFAULT '[]'::jsonb,
    package_no VARCHAR(96),
    popup_status VARCHAR(32) NOT NULL DEFAULT 'pending',
    popup_shown_at TIMESTAMPTZ,
    confirmed_at TIMESTAMPTZ,
    retry_count INTEGER NOT NULL DEFAULT 0,
    task_id VARCHAR(96),
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    operator_name VARCHAR(128) NOT NULL DEFAULT 'system',
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_admin_marketing_new_user_gift_record_activity
    ON admin_marketing_new_user_gift_record (activity_id, trigger_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_marketing_new_user_gift_record_member
    ON admin_marketing_new_user_gift_record (member_no, trigger_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_marketing_new_user_gift_record_issue_popup
    ON admin_marketing_new_user_gift_record (issue_status, popup_status, updated_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_admin_marketing_new_user_gift_record_payload
    ON admin_marketing_new_user_gift_record
    USING GIN (payload);

COMMENT ON TABLE admin_marketing_new_user_gift_record IS '后台新人注册礼触发和弹窗记录表';
