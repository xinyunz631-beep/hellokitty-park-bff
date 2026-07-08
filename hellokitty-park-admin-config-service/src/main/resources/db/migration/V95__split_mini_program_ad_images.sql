ALTER TABLE admin_mini_program_ad
    ADD COLUMN IF NOT EXISTS background_image VARCHAR(512),
    ADD COLUMN IF NOT EXISTS material_image VARCHAR(512),
    ADD COLUMN IF NOT EXISTS icon_image VARCHAR(512);

COMMENT ON COLUMN admin_mini_program_ad.background_image IS '广告背景图地址，独立对应前端 backgroundImage';
COMMENT ON COLUMN admin_mini_program_ad.material_image IS '广告内容图地址，独立对应前端 materialImage';
COMMENT ON COLUMN admin_mini_program_ad.icon_image IS '广告图标地址，独立对应前端 iconImage';

UPDATE admin_mini_program_ad
   SET background_image = COALESCE(background_image, image_url),
       material_image = COALESCE(material_image, mobile_image_url),
       icon_image = COALESCE(icon_image, image_url)
 WHERE background_image IS NULL
    OR material_image IS NULL
    OR icon_image IS NULL;
