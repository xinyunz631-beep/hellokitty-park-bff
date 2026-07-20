-- 票务商品分类名称：小程序 Tab 文案事实源，禁止运行时按枚举翻译。
ALTER TABLE admin_ticket_product
    ADD COLUMN IF NOT EXISTS classify_name VARCHAR(64);

-- 一次性回填持久化分类名（仅迁移种子，不是运行时映射）。
UPDATE admin_ticket_product
SET classify_name = CASE
        WHEN product_code LIKE 'HKP-PKG-SUMMER%' THEN '暑期套餐'
        WHEN product_type = 'combo' OR category_section = 'combo' THEN '套餐'
        WHEN product_type IN ('annualPass', 'annualCard')
            OR category_section IN ('annualPass', 'annualCard') THEN '年卡'
        WHEN product_type = 'fastPass' OR category_section = 'fastPass' THEN '快速通'
        ELSE '标准门票'
    END
WHERE classify_name IS NULL
   OR BTRIM(classify_name) = '';

ALTER TABLE admin_ticket_product
    ALTER COLUMN classify_name SET DEFAULT '标准门票',
    ALTER COLUMN classify_name SET NOT NULL;

COMMENT ON COLUMN admin_ticket_product.classify_name IS
    '票务分类展示名称，来自后台配置/持久化；小程序 Tab 文案只读此字段，禁止按 categorySection/productType 运行时翻译';
