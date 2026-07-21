-- 暑期套餐智游宝编码切换为官网 PFT 商品码（幂等）。
-- 家庭票：2026暑期官网2日家庭票 PFT202605201166740
-- 亲子票：2026暑期官网2日亲子票 PFT202511271135969
-- 当日/2日套餐按产品类型共用对应官网码；出票 quantity 不再按人数放大。

UPDATE admin_ticket_product
SET sku_rules = (
        SELECT jsonb_agg(
                   jsonb_set(elem, '{zhiyoubaoGoodsCode}', to_jsonb('PFT202605201166740'::text), TRUE)
                   ORDER BY ordinality
               )
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb))
                   WITH ORDINALITY AS t(elem, ordinality)
    ),
    updated_by = 'flyway-v111',
    updated_at = NOW(),
    version = version + 1
WHERE product_code IN (
        'HKP-PKG-SUMMER-FAM-SAME',
        'HKP-PKG-SUMMER-FAM-2D'
    )
  AND deleted = FALSE
  AND EXISTS (
        SELECT 1
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb)) elem
         WHERE COALESCE(elem ->> 'zhiyoubaoGoodsCode', '') IS DISTINCT FROM 'PFT202605201166740'
      );

UPDATE admin_ticket_product
SET sku_rules = (
        SELECT jsonb_agg(
                   jsonb_set(elem, '{zhiyoubaoGoodsCode}', to_jsonb('PFT202511271135969'::text), TRUE)
                   ORDER BY ordinality
               )
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb))
                   WITH ORDINALITY AS t(elem, ordinality)
    ),
    updated_by = 'flyway-v111',
    updated_at = NOW(),
    version = version + 1
WHERE product_code IN (
        'HKP-PKG-SUMMER-PC-SAME',
        'HKP-PKG-SUMMER-PC-2D'
    )
  AND deleted = FALSE
  AND EXISTS (
        SELECT 1
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb)) elem
         WHERE COALESCE(elem ->> 'zhiyoubaoGoodsCode', '') IS DISTINCT FROM 'PFT202511271135969'
      );
