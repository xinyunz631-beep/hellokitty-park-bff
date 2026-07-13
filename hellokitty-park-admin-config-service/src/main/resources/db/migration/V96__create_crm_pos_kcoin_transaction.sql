CREATE TABLE IF NOT EXISTS crm_member_kcoin_transaction (
    id BIGSERIAL PRIMARY KEY,
    transaction_no VARCHAR(128) NOT NULL,
    order_no VARCHAR(128) NOT NULL,
    member_no VARCHAR(64) NOT NULL,
    transaction_type VARCHAR(16) NOT NULL,
    amount_cent BIGINT NOT NULL,
    before_balance_cent BIGINT NOT NULL,
    after_balance_cent BIGINT NOT NULL,
    remark VARCHAR(256),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_crm_member_kcoin_transaction_no UNIQUE (transaction_no),
    CONSTRAINT ck_crm_member_kcoin_transaction_type CHECK (transaction_type IN ('DEBIT', 'REFUND')),
    CONSTRAINT ck_crm_member_kcoin_transaction_amount CHECK (amount_cent > 0),
    CONSTRAINT ck_crm_member_kcoin_transaction_balance CHECK (before_balance_cent >= 0 AND after_balance_cent >= 0)
);

COMMENT ON TABLE crm_member_kcoin_transaction IS '会员 K 币按分交易流水，承接 POS 真实扣款、退款和幂等校验';
COMMENT ON COLUMN crm_member_kcoin_transaction.id IS '自增主键';
COMMENT ON COLUMN crm_member_kcoin_transaction.transaction_no IS 'K 币交易编号，扣款和退款分别全局唯一';
COMMENT ON COLUMN crm_member_kcoin_transaction.order_no IS 'POS 原订单号，退款仍关联原订单';
COMMENT ON COLUMN crm_member_kcoin_transaction.member_no IS '会员编号';
COMMENT ON COLUMN crm_member_kcoin_transaction.transaction_type IS '交易类型：DEBIT 扣款，REFUND 退款';
COMMENT ON COLUMN crm_member_kcoin_transaction.amount_cent IS '交易金额，单位分，始终为正数';
COMMENT ON COLUMN crm_member_kcoin_transaction.before_balance_cent IS '交易前 K 币余额，单位分';
COMMENT ON COLUMN crm_member_kcoin_transaction.after_balance_cent IS '交易后 K 币余额，单位分';
COMMENT ON COLUMN crm_member_kcoin_transaction.remark IS '交易备注';
COMMENT ON COLUMN crm_member_kcoin_transaction.created_at IS '创建时间';
COMMENT ON COLUMN crm_member_kcoin_transaction.updated_at IS '更新时间';
COMMENT ON COLUMN crm_member_kcoin_transaction.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_crm_member_kcoin_transaction_member
    ON crm_member_kcoin_transaction (member_no, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_crm_member_kcoin_transaction_order
    ON crm_member_kcoin_transaction (order_no, created_at ASC);
