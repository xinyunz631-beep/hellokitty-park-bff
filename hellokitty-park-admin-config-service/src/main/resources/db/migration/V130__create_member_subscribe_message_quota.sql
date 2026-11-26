CREATE TABLE IF NOT EXISTS crm_member_subscribe_message_quota (
    id BIGSERIAL PRIMARY KEY,
    platform VARCHAR(32) NOT NULL DEFAULT 'WECHAT',
    app_id VARCHAR(64) NOT NULL,
    external_user_id VARCHAR(128) NOT NULL,
    template_id VARCHAR(128) NOT NULL,
    remaining_count INTEGER NOT NULL DEFAULT 0,
    total_granted_count INTEGER NOT NULL DEFAULT 0,
    total_consumed_count INTEGER NOT NULL DEFAULT 0,
    last_subscribed_at TIMESTAMPTZ,
    last_consumed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_crm_member_subscribe_quota_identity_tpl
        UNIQUE (platform, app_id, external_user_id, template_id),
    CONSTRAINT ck_crm_member_subscribe_quota_counts
        CHECK (remaining_count >= 0 AND total_granted_count >= 0 AND total_consumed_count >= 0)
);

CREATE INDEX IF NOT EXISTS idx_crm_member_subscribe_quota_identity
    ON crm_member_subscribe_message_quota (platform, app_id, external_user_id, updated_at DESC);

COMMENT ON TABLE crm_member_subscribe_message_quota IS
    '小程序用户按模板维度记录的一次性订阅消息剩余次数；小程序授权成功后 +1，三方发送成功 -1，微信返回 43101 自动清零';
COMMENT ON COLUMN crm_member_subscribe_message_quota.platform IS '渠道平台，默认 WECHAT';
COMMENT ON COLUMN crm_member_subscribe_message_quota.app_id IS '小程序 AppID';
COMMENT ON COLUMN crm_member_subscribe_message_quota.external_user_id IS '微信 OpenID 或外部用户标识';
COMMENT ON COLUMN crm_member_subscribe_message_quota.template_id IS '微信订阅消息模板 ID';
COMMENT ON COLUMN crm_member_subscribe_message_quota.remaining_count IS '当前估算可用订阅次数';
COMMENT ON COLUMN crm_member_subscribe_message_quota.total_granted_count IS '累计上报订阅成功次数';
COMMENT ON COLUMN crm_member_subscribe_message_quota.total_consumed_count IS '累计发送成功扣减次数';
