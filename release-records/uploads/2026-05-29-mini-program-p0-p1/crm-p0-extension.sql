CREATE TABLE IF NOT EXISTS crm_legacy_member_bind (
    id BIGSERIAL PRIMARY KEY,
    member_no VARCHAR(64) NOT NULL UNIQUE,
    phone VARCHAR(32) NOT NULL,
    legacy_member_no VARCHAR(64) NOT NULL,
    bind_status VARCHAR(32) NOT NULL DEFAULT 'BOUND',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_crm_legacy_member_bind_status CHECK (bind_status IN ('BOUND', 'UNBOUND'))
);

COMMENT ON TABLE crm_legacy_member_bind IS 'CRM 老会员绑定关系表';
COMMENT ON COLUMN crm_legacy_member_bind.member_no IS '当前小程序会员编号';
COMMENT ON COLUMN crm_legacy_member_bind.phone IS '老会员绑定手机号';
COMMENT ON COLUMN crm_legacy_member_bind.legacy_member_no IS '老会员编号';
COMMENT ON COLUMN crm_legacy_member_bind.bind_status IS '绑定状态';

CREATE INDEX IF NOT EXISTS idx_crm_legacy_member_bind_phone
    ON crm_legacy_member_bind (phone, bind_status);
