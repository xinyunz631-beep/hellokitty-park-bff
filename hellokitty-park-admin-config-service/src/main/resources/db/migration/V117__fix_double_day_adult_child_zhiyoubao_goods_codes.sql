-- 两大一小套餐出票挂：当日成人票（1日升级2日）/ 当日儿童票（1日升级2日）生产智游宝编码。
-- UAT 旧码 PST20240911970224 / PST20240911970228 在智游宝侧已不可用。

UPDATE admin_ticket_product
SET sku_rules = (
        SELECT jsonb_agg(
                   jsonb_set(elem, '{zhiyoubaoGoodsCode}', to_jsonb('PST202501171026761'::text), TRUE)
                   ORDER BY ordinality
               )
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb))
                   WITH ORDINALITY AS t(elem, ordinality)
    ),
    product_type = 'doubleDay',
    updated_by = 'flyway-v117',
    updated_at = NOW(),
    version = version + 1
WHERE product_code = '10940'
  AND deleted = FALSE
  AND EXISTS (
        SELECT 1
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb)) elem
         WHERE COALESCE(elem ->> 'zhiyoubaoGoodsCode', '') IS DISTINCT FROM 'PST202501171026761'
      );

UPDATE admin_ticket_product
SET sku_rules = (
        SELECT jsonb_agg(
                   jsonb_set(elem, '{zhiyoubaoGoodsCode}', to_jsonb('PST20241030992423'::text), TRUE)
                   ORDER BY ordinality
               )
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb))
                   WITH ORDINALITY AS t(elem, ordinality)
    ),
    product_type = 'doubleDay',
    updated_by = 'flyway-v117',
    updated_at = NOW(),
    version = version + 1
WHERE product_code = '10941'
  AND deleted = FALSE
  AND EXISTS (
        SELECT 1
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb)) elem
         WHERE COALESCE(elem ->> 'zhiyoubaoGoodsCode', '') IS DISTINCT FROM 'PST20241030992423'
      );
