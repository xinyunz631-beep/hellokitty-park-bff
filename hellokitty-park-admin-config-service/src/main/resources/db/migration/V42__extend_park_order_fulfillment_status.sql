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
