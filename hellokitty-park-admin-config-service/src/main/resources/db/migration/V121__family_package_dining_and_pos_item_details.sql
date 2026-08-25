-- 家庭套餐餐饮明细按最终套餐结构落库，两个 POS 兑换券同步券明细。
-- 产品套餐子项用 includes + itemDetails，小程序和管理端都能读到分类明细。
-- flyway:placeholderReplacement=false
-- JSON 美元引用后必须换行，避免 Flyway 把 ${ 当成占位符。

UPDATE admin_ticket_product
SET package_items = (
        SELECT COALESCE(jsonb_agg(
                   CASE
                       WHEN item.elem ->> 'itemNo' = 'PKG_ITEM_DINING_1'
                           THEN item.elem
                                || $dining$
{
                                    "includes": [
                                        "KT 矿泉水 1 瓶",
                                        "可乐 2 罐",
                                        "KITTY 主题套餐 1 份",
                                        "山笋扣肉套餐 1 份",
                                        "彩虹乐园儿童套餐 1 份",
                                        "脆皮炸鸡拼曲薯 1 份",
                                        "主题蛋糕 1 份",
                                        "定制凯蒂猫双层饮料杯 1 个",
                                        "定制主题徽章 1 个"
                                    ],
                                    "description": "原价464元城堡餐厅家庭套餐兑换券1张，含饮品、主食、小食、甜品和赠品，详见套餐明细",
                                    "itemDetails": [
                                        {
                                            "category": "饮品",
                                            "items": [
                                                {"name": "KT 矿泉水", "quantity": 1, "unit": "瓶", "text": "KT 矿泉水 1 瓶"},
                                                {"name": "可乐", "quantity": 2, "unit": "罐", "text": "可乐 2 罐"}
                                            ]
                                        },
                                        {
                                            "category": "主食",
                                            "items": [
                                                {"name": "KITTY 主题套餐", "quantity": 1, "unit": "份", "text": "KITTY 主题套餐 1 份"},
                                                {"name": "山笋扣肉套餐", "quantity": 1, "unit": "份", "text": "山笋扣肉套餐 1 份"},
                                                {"name": "彩虹乐园儿童套餐", "quantity": 1, "unit": "份", "text": "彩虹乐园儿童套餐 1 份"}
                                            ]
                                        },
                                        {
                                            "category": "小食",
                                            "items": [
                                                {"name": "脆皮炸鸡拼曲薯", "quantity": 1, "unit": "份", "text": "脆皮炸鸡拼曲薯 1 份"}
                                            ]
                                        },
                                        {
                                            "category": "甜品",
                                            "items": [
                                                {"name": "主题蛋糕", "quantity": 1, "unit": "份", "text": "主题蛋糕 1 份"}
                                            ]
                                        },
                                        {
                                            "category": "赠品",
                                            "items": [
                                                {"name": "定制凯蒂猫双层饮料杯", "quantity": 1, "unit": "个", "text": "定制凯蒂猫双层饮料杯 1 个"},
                                                {"name": "定制主题徽章", "quantity": 1, "unit": "个", "text": "定制主题徽章 1 个"}
                                            ]
                                        }
                                    ]
                                }$dining$::jsonb
                       WHEN item.elem ->> 'itemNo' = 'PKG_ITEM_PHOTO_3'
                           THEN item.elem
                                || $photo$
{
                                    "includes": [
                                        "VIP免排队 3人（身高>90cm）",
                                        "儿童驾照 1份",
                                        "7寸照片 3张",
                                        "水晶框 3个/封面 1个"
                                    ],
                                    "description": "环球之旅亲子旅拍兑换券1张，含VIP免排队、儿童驾照、照片和相框，详见券明细",
                                    "itemDetails": [
                                        {
                                            "category": "券明细",
                                            "items": [
                                                {"name": "VIP免排队（身高>90cm）", "quantity": 3, "unit": "人", "text": "VIP免排队 3人（身高>90cm）"},
                                                {"name": "儿童驾照", "quantity": 1, "unit": "份", "text": "儿童驾照 1份"},
                                                {"name": "7寸照片", "quantity": 3, "unit": "张", "text": "7寸照片 3张"},
                                                {"name": "水晶框/封面", "quantity": 1, "unit": "套", "text": "水晶框 3个/封面 1个"}
                                            ]
                                        }
                                    ]
                                }$photo$::jsonb
                       ELSE item.elem
                   END
                   ORDER BY item.ordinality
               ), package_items)
          FROM jsonb_array_elements(package_items) WITH ORDINALITY AS item(elem, ordinality)
    ),
    updated_at = CURRENT_TIMESTAMP
WHERE product_code = 'HKP-PKG-FAMILY-1088';

UPDATE admin_mall_product
   SET subtitle = '城堡餐厅家庭套餐，含饮品、主食、小食、甜品和赠品',
       linked_biz_rule_text = '饮品：KT 矿泉水 1 瓶、可乐 2 罐；主食：KITTY 主题套餐、山笋扣肉套餐、彩虹乐园儿童套餐各 1 份；小食：脆皮炸鸡拼曲薯 1 份；甜品：主题蛋糕 1 份；赠品：定制凯蒂猫双层饮料杯、定制主题徽章各 1 个',
       param_groups = $pg1$
{
           "饮品": "KT 矿泉水 1 瓶、可乐 2 罐",
           "主食": "KITTY 主题套餐 1 份、山笋扣肉套餐 1 份、彩虹乐园儿童套餐 1 份",
           "小食": "脆皮炸鸡拼曲薯 1 份",
           "甜品": "主题蛋糕 1 份",
           "赠品": "定制凯蒂猫双层饮料杯 1 个、定制主题徽章 1 个"
       }$pg1$::jsonb,
       detail_html = '<h3>餐饮套餐明细</h3><p>饮品：KT 矿泉水 1 瓶、可乐 2 罐</p><p>主食：KITTY 主题套餐 1 份、山笋扣肉套餐 1 份、彩虹乐园儿童套餐 1 份</p><p>小食：脆皮炸鸡拼曲薯 1 份</p><p>甜品：主题蛋糕 1 份</p><p>赠品：定制凯蒂猫双层饮料杯 1 个、定制主题徽章 1 个</p>',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE product_code = '20100073929'
   AND deleted = FALSE;

UPDATE admin_mall_product
   SET subtitle = '环球之旅亲子旅拍兑换商品，含驾照、照片和相框',
       linked_biz_rule_text = 'VIP免排队 3人（身高>90cm）、儿童驾照 1份、7寸照片 3张、水晶框 3个/封面 1个',
       param_groups = $pg2$
{
           "券明细": "VIP免排队 3人（身高>90cm）、儿童驾照 1份、7寸照片 3张、水晶框 3个/封面 1个"
       }$pg2$::jsonb,
       detail_html = '<h3>券明细</h3><p>VIP免排队 3人（身高>90cm）</p><p>儿童驾照 1份</p><p>7寸照片 3张</p><p>水晶框 3个/封面 1个</p>',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE product_code = '11406073736'
   AND deleted = FALSE;

UPDATE admin_marketing_coupon_template
   SET payload = jsonb_set(
                   jsonb_set(
                       jsonb_set(
                           jsonb_set(payload, '{description}', to_jsonb('城堡餐厅家庭套餐：饮品KT矿泉水1瓶+可乐2罐；主食KITTY主题套餐/山笋扣肉套餐/彩虹乐园儿童套餐各1份；小食脆皮炸鸡拼曲薯1份；甜品主题蛋糕1份；赠品定制杯和徽章各1个'::text), TRUE),
                           '{includes}',
                           $inc1$["KT 矿泉水 1 瓶","可乐 2 罐","KITTY 主题套餐 1 份","山笋扣肉套餐 1 份","彩虹乐园儿童套餐 1 份","脆皮炸鸡拼曲薯 1 份","主题蛋糕 1 份","定制凯蒂猫双层饮料杯 1 个","定制主题徽章 1 个"]$inc1$::jsonb,
                           TRUE
                       ),
                       '{itemDetails}',
                       $dt1$[
                           {"category":"饮品","items":[{"name":"KT 矿泉水","quantity":1,"unit":"瓶","text":"KT 矿泉水 1 瓶"},{"name":"可乐","quantity":2,"unit":"罐","text":"可乐 2 罐"}]},
                           {"category":"主食","items":[{"name":"KITTY 主题套餐","quantity":1,"unit":"份","text":"KITTY 主题套餐 1 份"},{"name":"山笋扣肉套餐","quantity":1,"unit":"份","text":"山笋扣肉套餐 1 份"},{"name":"彩虹乐园儿童套餐","quantity":1,"unit":"份","text":"彩虹乐园儿童套餐 1 份"}]},
                           {"category":"小食","items":[{"name":"脆皮炸鸡拼曲薯","quantity":1,"unit":"份","text":"脆皮炸鸡拼曲薯 1 份"}]},
                           {"category":"甜品","items":[{"name":"主题蛋糕","quantity":1,"unit":"份","text":"主题蛋糕 1 份"}]},
                           {"category":"赠品","items":[{"name":"定制凯蒂猫双层饮料杯","quantity":1,"unit":"个","text":"定制凯蒂猫双层饮料杯 1 个"},{"name":"定制主题徽章","quantity":1,"unit":"个","text":"定制主题徽章 1 个"}]}
                       ]$dt1$::jsonb,
                       TRUE
                   ),
                   '{updatedAt}',
                   to_jsonb(to_char(CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI')),
                   TRUE
               ),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE record_id = 'HKP-PKG-1088-DINING-CASTLE'
   AND deleted = FALSE;

UPDATE admin_marketing_coupon_template
   SET payload = jsonb_set(
                   jsonb_set(
                       jsonb_set(
                           jsonb_set(payload, '{description}', to_jsonb('环球之旅亲子旅拍：VIP免排队3人（身高>90cm）、儿童驾照1份、7寸照片3张、水晶框3个/封面1个'::text), TRUE),
                           '{includes}',
                           $inc2$["VIP免排队 3人（身高>90cm）","儿童驾照 1份","7寸照片 3张","水晶框 3个/封面 1个"]$inc2$::jsonb,
                           TRUE
                       ),
                       '{itemDetails}',
                       $dt2$[
                           {"category":"券明细","items":[{"name":"VIP免排队（身高>90cm）","quantity":3,"unit":"人","text":"VIP免排队 3人（身高>90cm）"},{"name":"儿童驾照","quantity":1,"unit":"份","text":"儿童驾照 1份"},{"name":"7寸照片","quantity":3,"unit":"张","text":"7寸照片 3张"},{"name":"水晶框/封面","quantity":1,"unit":"套","text":"水晶框 3个/封面 1个"}]}
                       ]$dt2$::jsonb,
                       TRUE
                   ),
                   '{updatedAt}',
                   to_jsonb(to_char(CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI')),
                   TRUE
               ),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE record_id = 'HKP-PKG-1088-PHOTO-FAMILY'
   AND deleted = FALSE;

UPDATE promotion_coupon_template
   SET description = '城堡餐厅家庭套餐：饮品KT矿泉水1瓶+可乐2罐；主食KITTY主题套餐/山笋扣肉套餐/彩虹乐园儿童套餐各1份；小食脆皮炸鸡拼曲薯1份；甜品主题蛋糕1份；赠品定制杯和徽章各1个',
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE template_no = 'HKP-PKG-1088-DINING-CASTLE'
   AND deleted = FALSE;

UPDATE promotion_coupon_template
   SET description = '环球之旅亲子旅拍：VIP免排队3人（身高>90cm）、儿童驾照1份、7寸照片3张、水晶框3个/封面1个',
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE template_no = 'HKP-PKG-1088-PHOTO-FAMILY'
   AND deleted = FALSE;
