-- 将暑期套餐四款截止日期从 2026-08-31 纠正为 2026-07-31（幂等）。
-- 说明：V105 首次已在 UAT 执行（含 08-31），不可再改 V105 文件内容，故用 V106 修正业务日期。
-- 同步：sku_rules[].name 与 title 相同时小程序会拼 `${title} ${skuName}` 导致标题重复，统一改为「标准票」。

UPDATE admin_ticket_product
SET sale_end_at = TIMESTAMPTZ '2026-07-31 23:59:59+08',
    visit_end_at = DATE '2026-07-31',
    expired_at = TIMESTAMPTZ '2026-07-31 23:59:59+08',
    updated_by = 'flyway-v106',
    updated_at = NOW()
WHERE product_code IN (
        'HKP-PKG-SUMMER-PC-SAME',
        'HKP-PKG-SUMMER-FAM-SAME',
        'HKP-PKG-SUMMER-PC-2D',
        'HKP-PKG-SUMMER-FAM-2D'
    )
  AND deleted = FALSE
  AND (
        sale_end_at IS DISTINCT FROM TIMESTAMPTZ '2026-07-31 23:59:59+08'
        OR visit_end_at IS DISTINCT FROM DATE '2026-07-31'
        OR expired_at IS DISTINCT FROM TIMESTAMPTZ '2026-07-31 23:59:59+08'
      );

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
    updated_by = 'flyway-v106',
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
