-- 家庭套餐第四条设备速享卡已删除，目录只保留 6 个子项。

UPDATE admin_ticket_product
SET package_items = (
        SELECT COALESCE(jsonb_agg(item.elem ORDER BY item.ordinality), '[]'::jsonb)
          FROM jsonb_array_elements(package_items) WITH ORDINALITY AS item(elem, ordinality)
         WHERE item.elem ->> 'itemNo' IS DISTINCT FROM 'PKG_ITEM_FAST_PASS_4'
    ),
    updated_at = CURRENT_TIMESTAMP
WHERE product_code = 'HKP-PKG-FAMILY-1088';
