-- 家庭套餐第五条明星见面会：详情追加合影券说明。
-- 美元引用与 JSON 花括号分行，避免被当成占位符。

UPDATE admin_ticket_product
SET package_items = (
        SELECT COALESCE(jsonb_agg(
                   CASE
                       WHEN item.elem ->> 'itemNo' = 'PKG_ITEM_MASCOT_5'
                           THEN item.elem
                                || $mascot$
{
    "includes": [
        "见面会核销3次",
        "明星见面会合影券一张，仅限三人一起合影，可参考节目单任选一场"
    ],
    "description": "主码含3次见面会核销，赠送不退款；含明星见面会合影券一张，仅限三人一起合影，可参考节目单任选一场",
    "usageRuleNote": "明星见面会合影券一张，仅限三人一起合影，可参考节目单任选一场",
    "itemDetails": [
        {
            "category": "套餐子项明细",
            "items": [
                {"name": "见面会核销", "quantity": 3, "unit": "次", "text": "见面会核销3次"},
                {"name": "明星见面会合影券", "quantity": 1, "unit": "张", "text": "明星见面会合影券一张，仅限三人一起合影，可参考节目单任选一场"}
            ]
        }
    ]
}
$mascot$::jsonb
                       ELSE item.elem
                   END
                   ORDER BY item.ordinality
               ), package_items)
          FROM jsonb_array_elements(package_items) WITH ORDINALITY AS item(elem, ordinality)
    ),
    updated_at = CURRENT_TIMESTAMP
WHERE product_code = 'HKP-PKG-FAMILY-1088';
