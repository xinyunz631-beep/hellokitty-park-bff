-- 暑期套餐智游宝商品编码切换为 2026 年暑期码（幂等）。
-- 当日套餐挂：2026年暑期2日成人票(当日) PST202607091174328
-- 2日套餐挂：2026年暑期2日成人票 PST202501171026761
-- 套餐仍按 packagePersonCount 放大 quantity，统一使用成人码。

UPDATE admin_ticket_product
SET sku_rules = (
        SELECT jsonb_agg(
                   jsonb_set(elem, '{zhiyoubaoGoodsCode}', to_jsonb('PST202607091174328'::text), TRUE)
                   ORDER BY ordinality
               )
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb))
                   WITH ORDINALITY AS t(elem, ordinality)
    ),
    updated_by = 'flyway-v109',
    updated_at = NOW(),
    version = version + 1
WHERE product_code IN (
        'HKP-PKG-SUMMER-PC-SAME',
        'HKP-PKG-SUMMER-FAM-SAME'
    )
  AND deleted = FALSE
  AND EXISTS (
        SELECT 1
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb)) elem
         WHERE COALESCE(elem ->> 'zhiyoubaoGoodsCode', '') IS DISTINCT FROM 'PST202607091174328'
      );

UPDATE admin_ticket_product
SET sku_rules = (
        SELECT jsonb_agg(
                   jsonb_set(elem, '{zhiyoubaoGoodsCode}', to_jsonb('PST202501171026761'::text), TRUE)
                   ORDER BY ordinality
               )
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb))
                   WITH ORDINALITY AS t(elem, ordinality)
    ),
    updated_by = 'flyway-v109',
    updated_at = NOW(),
    version = version + 1
WHERE product_code IN (
        'HKP-PKG-SUMMER-PC-2D',
        'HKP-PKG-SUMMER-FAM-2D'
    )
  AND deleted = FALSE
  AND EXISTS (
        SELECT 1
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb)) elem
         WHERE COALESCE(elem ->> 'zhiyoubaoGoodsCode', '') IS DISTINCT FROM 'PST202501171026761'
      );
