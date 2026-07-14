ALTER TABLE admin_ticket_product
    DROP CONSTRAINT IF EXISTS ck_admin_ticket_product_type;

ALTER TABLE admin_ticket_product
    ADD CONSTRAINT ck_admin_ticket_product_type
        CHECK (product_type IN (
            'singleDay',
            'sameDay',
            'doubleDay',
            'annualPass',
            'combo',
            'night',
            'channel',
            'monthPass',
            'activityPass',
            'multiUseCard',
            'fastPass'
        ));

COMMENT ON COLUMN admin_ticket_product.product_type IS '票务商品类型：singleDay=单日门票/sameDay=当日票/doubleDay=双日票/annualPass=年卡/combo=套票/night=夜场票/channel=渠道票/monthPass=月卡/activityPass=活动卡/multiUseCard=次卡/fastPass=快速通';

-- Only migrate the six current double-day products when both the product code
-- and the Zhiyoubao goods code still match. This avoids reclassifying the old
-- same-day products that previously reused product codes 10943 and 10944.
WITH double_day_products(product_code, goods_code, keep_same_day_badge) AS (
    VALUES
        ('10940', 'PST202501171026761', FALSE),
        ('10941', 'PST20241030992423', FALSE),
        ('10942', 'PST20161110078616', FALSE),
        ('10943', 'PST202607091174328', TRUE),
        ('10944', 'PST202607091174329', TRUE),
        ('10945', 'PST202607091174330', TRUE)
)
UPDATE admin_ticket_product product
   SET product_type = 'doubleDay',
       badge_text = CASE
           WHEN target.keep_same_day_badge
               THEN COALESCE(NULLIF(BTRIM(product.badge_text), ''), '当日票')
           ELSE product.badge_text
       END,
       updated_by = 'flyway-v98',
       updated_at = CURRENT_TIMESTAMP,
       version = product.version + 1
  FROM double_day_products target
 WHERE product.product_code = target.product_code
   AND product.deleted = FALSE
   AND EXISTS (
       SELECT 1
         FROM jsonb_array_elements(COALESCE(product.sku_rules, '[]'::jsonb)) rule
        WHERE rule ->> 'zhiyoubaoGoodsCode' = target.goods_code
   );
