ALTER TABLE admin_mall_product
    ADD COLUMN IF NOT EXISTS sales_count INTEGER NOT NULL DEFAULT 0;

COMMENT ON COLUMN admin_mall_product.sales_count IS '商城商品销量数，来自 H5 商城 searchProduct.quantity 同步，用于小程序首页销量排序和展示';

CREATE INDEX IF NOT EXISTS idx_admin_mall_product_sales
    ON admin_mall_product (sales_count DESC, updated_at DESC, id DESC)
    WHERE deleted = FALSE;
