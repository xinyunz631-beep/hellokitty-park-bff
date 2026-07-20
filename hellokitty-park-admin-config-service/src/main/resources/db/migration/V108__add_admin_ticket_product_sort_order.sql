-- 门票商品展示排序：管理端拖拽/序号编辑与小程序列表共用同一 sort_order。
ALTER TABLE admin_ticket_product
    ADD COLUMN IF NOT EXISTS sort_order INTEGER;

-- 按当前列表习惯（更新时间倒序）回填连续序号，保证迁移后展示顺序不变。
UPDATE admin_ticket_product product
SET sort_order = ranked.rn
FROM (
    SELECT id,
           ROW_NUMBER() OVER (ORDER BY updated_at DESC, id DESC) AS rn
      FROM admin_ticket_product
     WHERE deleted = FALSE
) ranked
WHERE product.id = ranked.id
  AND product.sort_order IS NULL;

UPDATE admin_ticket_product
SET sort_order = 0
WHERE sort_order IS NULL;

ALTER TABLE admin_ticket_product
    ALTER COLUMN sort_order SET DEFAULT 0,
    ALTER COLUMN sort_order SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_admin_ticket_product_sort_order
    ON admin_ticket_product (sort_order ASC, updated_at DESC, id ASC)
    WHERE deleted = FALSE;

COMMENT ON COLUMN admin_ticket_product.sort_order IS
    '门票商品展示排序，从 1 开始；管理端拖拽/序号编辑与小程序 BFF 商品列表共用';
