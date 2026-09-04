-- 城堡餐厅 POS 正数量退单被识别为原单退货后的尝试记录。
-- 首次退单被拒后收银员会用新单号重试，此表用于让重试单在更长窗口内仍能匹配到同一原单。
CREATE TABLE IF NOT EXISTS thirdparty_pos_mobile_return_attempt (
    id BIGSERIAL PRIMARY KEY,
    return_bill_no VARCHAR(128) NOT NULL,
    original_order_id VARCHAR(128) NOT NULL,
    user_id VARCHAR(128) NOT NULL,
    product_store_id VARCHAR(64),
    store_type VARCHAR(32),
    product_info TEXT NOT NULL,
    match_mode VARCHAR(32) NOT NULL,
    attempt_status VARCHAR(32) NOT NULL,
    error_code VARCHAR(128),
    error_message VARCHAR(512),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_pos_mobile_return_attempt_bill_original UNIQUE (return_bill_no, original_order_id)
);

CREATE INDEX IF NOT EXISTS idx_pos_mobile_return_attempt_original_status
    ON thirdparty_pos_mobile_return_attempt (original_order_id, attempt_status);

CREATE INDEX IF NOT EXISTS idx_pos_mobile_return_attempt_created_at
    ON thirdparty_pos_mobile_return_attempt (created_at);

COMMENT ON TABLE thirdparty_pos_mobile_return_attempt IS 'POS 正数量退单匹配原单的尝试记录，供重试单号跨窗口续退';
COMMENT ON COLUMN thirdparty_pos_mobile_return_attempt.return_bill_no IS 'POS 退单流水号（confirmOrder billNum）';
COMMENT ON COLUMN thirdparty_pos_mobile_return_attempt.original_order_id IS '被识别为退货目标的原销售单号';
COMMENT ON COLUMN thirdparty_pos_mobile_return_attempt.match_mode IS 'ADJACENT=紧邻窗口匹配 RETRY=失败重试窗口匹配 MANUAL=人工补录';
COMMENT ON COLUMN thirdparty_pos_mobile_return_attempt.attempt_status IS 'MATCHED=已匹配处理中 COMPLETED=退货完成 FAILED=退货失败';
