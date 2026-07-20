-- 将暑期套餐四款 sku_rules[].name 统一为「标准票」（幂等）。
-- 说明：sku_rules[].name 与 title 相同时小程序会拼 `${title} ${skuName}` 导致标题重复。
-- V106 已在 UAT 执行（仅截止日期纠正，checksum=771136774），不可再改 V106，故用 V107 修正 SKU 名称。

UPDATE admin_ticket_product
SET sku_rules = COALESCE(
        (
            SELECT jsonb_agg(
                       jsonb_set(elem, '{name}', to_jsonb('标准票'::text), TRUE)
                       ORDER BY ordinality
                   )
              FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb))
                       WITH ORDINALITY AS t(elem, ordinality)
        ),
        '[]'::jsonb
    ),
    updated_by = 'flyway-v107',
    updated_at = NOW(),
    version = version + 1
WHERE product_code IN (
        'HKP-PKG-SUMMER-PC-SAME',
        'HKP-PKG-SUMMER-FAM-SAME',
        'HKP-PKG-SUMMER-PC-2D',
        'HKP-PKG-SUMMER-FAM-2D'
    )
  AND deleted = FALSE
  AND EXISTS (
        SELECT 1
          FROM jsonb_array_elements(COALESCE(sku_rules, '[]'::jsonb)) elem
         WHERE COALESCE(elem ->> 'name', '') IS DISTINCT FROM '标准票'
      );
