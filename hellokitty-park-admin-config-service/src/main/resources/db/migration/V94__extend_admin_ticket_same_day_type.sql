ALTER TABLE admin_ticket_product
    DROP CONSTRAINT IF EXISTS ck_admin_ticket_product_type;

ALTER TABLE admin_ticket_product
    ADD CONSTRAINT ck_admin_ticket_product_type
        CHECK (product_type IN (
            'singleDay',
            'sameDay',
            'annualPass',
            'combo',
            'night',
            'channel',
            'monthPass',
            'activityPass',
            'multiUseCard',
            'fastPass'
        ));

COMMENT ON COLUMN admin_ticket_product.product_type IS '票务商品类型：singleDay=单日门票/sameDay=当日票/annualPass=年卡/combo=套票/night=夜场票/channel=渠道票/monthPass=月卡/activityPass=活动卡/multiUseCard=次卡/fastPass=快速通';
