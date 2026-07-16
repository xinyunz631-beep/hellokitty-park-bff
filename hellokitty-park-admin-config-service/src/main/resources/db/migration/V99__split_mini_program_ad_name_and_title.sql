ALTER TABLE admin_mini_program_ad
    ADD COLUMN IF NOT EXISTS ad_name VARCHAR(128);

UPDATE admin_mini_program_ad
   SET ad_name = COALESCE(NULLIF(BTRIM(title), ''), ad_no)
 WHERE ad_name IS NULL
    OR BTRIM(ad_name) = '';

ALTER TABLE admin_mini_program_ad
    ALTER COLUMN ad_name SET NOT NULL,
    ALTER COLUMN title DROP NOT NULL;

COMMENT ON COLUMN admin_mini_program_ad.ad_name IS '广告运营名称';
COMMENT ON COLUMN admin_mini_program_ad.title IS '端侧展示标题，可为空';
