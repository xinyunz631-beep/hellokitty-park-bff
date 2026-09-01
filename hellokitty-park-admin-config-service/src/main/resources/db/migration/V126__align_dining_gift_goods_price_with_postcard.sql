-- 城堡餐厅家庭套餐兑换商品对齐新人礼-小礼物 / 10816033345：维护真实目录价，POS 仍扫原编码。
-- 餐饮结算 390，与套餐付费项、旅拍 298 同一口径。

UPDATE admin_shenda_goods_master
   SET sell_price_cent = 39000,
       updated_by = 'hkp-dining-gift-price',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE goods_code = '20100073929'
   AND deleted = FALSE
   AND COALESCE(sell_price_cent, 0) = 0;

UPDATE admin_mall_product
   SET min_price = 39000,
       max_price = 39000,
       market_min_price = 39000,
       market_max_price = 39000,
       updated_by = 'hkp-dining-gift-price',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE product_code = '20100073929'
   AND deleted = FALSE
   AND COALESCE(min_price, 0) = 0;
