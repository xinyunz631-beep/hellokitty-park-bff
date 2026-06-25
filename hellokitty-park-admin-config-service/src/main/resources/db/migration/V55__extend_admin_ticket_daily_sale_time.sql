ALTER TABLE admin_ticket_product
    ADD COLUMN IF NOT EXISTS daily_sale_start_time VARCHAR(5),
    ADD COLUMN IF NOT EXISTS daily_sale_end_time VARCHAR(5),
    ADD COLUMN IF NOT EXISTS entry_time_text VARCHAR(64);

UPDATE admin_ticket_product
   SET daily_sale_start_time = COALESCE(NULLIF(TRIM(daily_sale_start_time), ''), '00:00'),
       daily_sale_end_time = COALESCE(NULLIF(TRIM(daily_sale_end_time), ''), '16:00'),
       entry_time_text = COALESCE(NULLIF(TRIM(entry_time_text), ''), '10:00-16:00')
 WHERE daily_sale_start_time IS NULL
    OR TRIM(daily_sale_start_time) = ''
    OR daily_sale_end_time IS NULL
    OR TRIM(daily_sale_end_time) = ''
    OR entry_time_text IS NULL
    OR TRIM(entry_time_text) = '';

ALTER TABLE admin_ticket_product
    ALTER COLUMN daily_sale_start_time SET DEFAULT '00:00',
    ALTER COLUMN daily_sale_end_time SET DEFAULT '16:00',
    ALTER COLUMN entry_time_text SET DEFAULT '10:00-16:00',
    ALTER COLUMN daily_sale_start_time SET NOT NULL,
    ALTER COLUMN daily_sale_end_time SET NOT NULL,
    ALTER COLUMN entry_time_text SET NOT NULL;

ALTER TABLE admin_ticket_product
    DROP CONSTRAINT IF EXISTS ck_admin_ticket_product_daily_sale_time;

ALTER TABLE admin_ticket_product
    ADD CONSTRAINT ck_admin_ticket_product_daily_sale_time
        CHECK (
            daily_sale_start_time ~ '^(?:[01][0-9]|2[0-3]):[0-5][0-9]$'
            AND daily_sale_end_time ~ '^(?:[01][0-9]|2[0-3]):[0-5][0-9]$'
            AND daily_sale_start_time < daily_sale_end_time
        );

COMMENT ON COLUMN admin_ticket_product.daily_sale_start_time IS '每日售卖开始时间，HH:mm';
COMMENT ON COLUMN admin_ticket_product.daily_sale_end_time IS '每日售卖截止时间，HH:mm';
COMMENT ON COLUMN admin_ticket_product.entry_time_text IS '小程序展示的入园时间文案';
