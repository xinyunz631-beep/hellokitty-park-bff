-- 发布 V95__split_mini_program_ad_images.sql 后执行。
-- 目标：吃喝玩乐资源位的 backgroundImage 使用详情页横版头图，materialImage/iconImage 保持首页入口方图。
WITH play_life_images(ad_no, background_image) AS (
    VALUES
        ('MP_AD_index_index_play_life_c01148a8', 'https://ty.hellokittypark.cn/ng/image-cdn/pubilc_article_6ae98ec3-54e6-460e-a9de-2be052acb702.png'),
        ('MP_AD_index_index_play_life_80eb4dd4', 'https://ty.hellokittypark.cn/ng/image-cdn/pubilc_article_e4f75c3b-c4a9-4e46-bb7b-8c9e89ba9c1b.jpeg'),
        ('MP_AD_index_index_play_life_20fb7905', 'https://ty.hellokittypark.cn/ng/image-cdn/10012_article_03dd1577-bf02-4ac8-8ce5-9acd9e0d27c0.jpeg'),
        ('MP_AD_index_index_play_life_b5983589', 'https://ty.hellokittypark.cn/ng/image-cdn/10013_article_f240e40b-c60f-46b6-9b75-361e434e8233.jpeg'),
        ('MP_AD_index_index_play_life_a7fb9be2', 'https://ty.hellokittypark.cn/ng/image-cdn/10015_article_48077017-a4bb-49e5-97f9-a3dd9a8926d1.jpeg'),
        ('MP_AD_index_index_play_life_5f5ebd8a', 'https://ty.hellokittypark.cn/ng/image-cdn/10016_article_518d4bfa-9063-493e-af08-f90d709da6e2.jpeg'),
        ('MP_AD_index_index_play_life_32c70cc3', 'https://ty.hellokittypark.cn/ng/image-cdn/10017_article_becce7d0-c3bd-4afa-a9b2-7d23feabcee3.jpeg'),
        ('MP_AD_index_index_play_life_714ec47c', 'https://ty.hellokittypark.cn/ng/image-cdn/10018_article_7b9658f6-7bb8-4005-be58-f41bde640965.jpeg'),
        ('MP_AD_index_index_play_life_42bd2087', 'https://ty.hellokittypark.cn/ng/image-cdn/10020_article_373275a2-e337-4f29-94c8-e774c2d7b19e.jpeg')
)
UPDATE admin_mini_program_ad ad
   SET background_image = play_life_images.background_image,
       material_image = COALESCE(ad.material_image, ad.mobile_image_url, ad.image_url),
       icon_image = COALESCE(ad.icon_image, ad.image_url),
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = ad.version + 1
  FROM play_life_images
 WHERE ad.ad_no = play_life_images.ad_no
   AND ad.page_code = 'index'
   AND ad.slot_code = 'index_play_life'
   AND ad.deleted = FALSE;

SELECT ad_no, title, image_url, mobile_image_url, background_image, material_image, icon_image
  FROM admin_mini_program_ad
 WHERE page_code = 'index'
   AND slot_code = 'index_play_life'
   AND deleted = FALSE
 ORDER BY sort_order, id;
