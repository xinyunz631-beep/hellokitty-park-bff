ALTER TABLE park_order
    DROP CONSTRAINT IF EXISTS ck_park_order_fulfillment_status;

ALTER TABLE park_order
    ADD CONSTRAINT ck_park_order_fulfillment_status CHECK (
        fulfillment_status IN (
            'NOT_STARTED',
            'PROCESSING',
            'WAIT_USE',
            'PART_USED',
            'USED',
            'FULFILLED',
            'FAILED',
            'CANCELED',
            'REFUNDED'
        )
    );

ALTER TABLE park_order_fulfillment
    DROP CONSTRAINT IF EXISTS ck_park_order_fulfillment_status;

ALTER TABLE park_order_fulfillment
    ADD CONSTRAINT ck_park_order_fulfillment_status CHECK (
        fulfillment_status IN (
            'PENDING',
            'PROCESSING',
            'SUCCESS',
            'WAIT_USE',
            'PART_USED',
            'USED',
            'FULFILLED',
            'FAILED',
            'CANCELED',
            'REFUNDED'
        )
    );

CREATE INDEX IF NOT EXISTS idx_park_order_fulfillment_ticket_code
    ON park_order_fulfillment (voucher_code)
    WHERE scene_type = 'TICKET' AND vendor = 'ZHIYOUBAO';

COMMENT ON COLUMN park_order_fulfillment.voucher_payload IS
    '履约凭证扩展数据；票务订单保存智游宝出票字段、二维码字段和订单状态回调快照';
