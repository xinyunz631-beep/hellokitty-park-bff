CREATE INDEX IF NOT EXISTS idx_pos_mobile_return_source_bill_no
    ON thirdparty_pos_mobile_return ((response_payload ->> 'sourceReturnBillNo'))
    WHERE response_payload ? 'sourceReturnBillNo';
