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
