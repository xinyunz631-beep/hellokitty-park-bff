-- =============================================================================
-- PROD 手工执行包：家庭套餐 HKP-PKG-FAMILY-1088 配置 + 订单列表索引
-- 日期：2026-08-25
-- 来源：admin-config Flyway V118 ~ V123（与 uat 分支一致）
--
-- 执行说明：
-- 1. 在生产 PostgreSQL（hellokitty_park）执行本文件，建议事务外按段执行或整文件一次执行。
-- 2. 前置：生产已有商品 HKP-PKG-FAMILY-1088，以及券模板
--    HKP-PKG-1088-DINING-CASTLE / HKP-PKG-1088-PHOTO-FAMILY / HKP-PKG-1088-MALL-60。
-- 3. 本脚本可重复执行（UPDATE/ON CONFLICT/IF NOT EXISTS）；不删历史订单履约快照。
-- 4. 若稍后发布 admin-config 且 Flyway 会跑 V118~V123，可二选一：
--    A) 先发 jar 让 Flyway 自动跑（可不手工执行本文件）；
--    B) 先手工执行本文件，再发 jar：Flyway 会再跑一遍相同脚本（应幂等）。
--    切勿只手工跑完却把 Flyway 历史跳过版本，除非明确 insert 过 history。
-- 5. 本轮不自动写 flyway_schema_history_admin_config。
-- =============================================================================


-- >>> [1/6] BEGIN V118__optimize_order_list_indexes.sql

-- 小程序/后台订单列表：补齐迁移里写过但 UAT 未落地的 btree，避免 park_order 14 万行全表扫。

CREATE INDEX IF NOT EXISTS idx_park_order_user_scene_created
    ON park_order (user_id, scene_type, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_park_order_user_scene_status
    ON park_order (user_id, scene_type, order_status, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_park_order_admin_created
    ON park_order (created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_park_order_admin_status
    ON park_order (scene_type, order_status, channel, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_park_order_contact_phone
    ON park_order (contact_phone, created_at DESC)
    WHERE deleted = FALSE
      AND contact_phone IS NOT NULL
      AND contact_phone <> '';

CREATE INDEX IF NOT EXISTS idx_park_order_context_member_no
    ON park_order ((context_payload ->> 'memberNo'), created_at DESC)
    WHERE deleted = FALSE
      AND NULLIF(context_payload ->> 'memberNo', '') IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_park_order_context_member_phone
    ON park_order ((context_payload ->> 'memberPhone'), created_at DESC)
    WHERE deleted = FALSE
      AND NULLIF(context_payload ->> 'memberPhone', '') IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_park_order_item_order_no
    ON park_order_item (order_no, id ASC);

CREATE INDEX IF NOT EXISTS idx_park_order_fulfillment_order
    ON park_order_fulfillment (order_no, fulfillment_status);

CREATE INDEX IF NOT EXISTS idx_park_order_refund_order_status
    ON park_order_refund (order_no, refund_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_member_annual_card_holder_mobile
    ON member_annual_card (holder_mobile)
    WHERE deleted = FALSE;

COMMENT ON INDEX idx_park_order_user_scene_created IS '小程序按用户+业态+下单时间翻页';
COMMENT ON INDEX idx_park_order_admin_created IS '后台订单列表按创建时间倒序';
COMMENT ON INDEX idx_park_order_contact_phone IS '会员范围列表按联系人手机精确匹配';
COMMENT ON INDEX idx_park_order_context_member_no IS '会员范围列表按 context.memberNo 精确匹配';
COMMENT ON INDEX idx_park_order_context_member_phone IS '会员范围列表按 context.memberPhone 精确匹配';

-- <<< END V118__optimize_order_list_indexes.sql


-- >>> [2/6] BEGIN V119__adjust_family_package_settle_and_gifts.sql

-- 家庭套餐 HKP-PKG-FAMILY-1088：按运营结算表重定价。
-- 付费项 390 + 400 + 298 = 1088；赠品结算 0，后台不可退。
UPDATE admin_ticket_product
SET package_items = $json$[
    {
        "itemNo": "PKG_ITEM_DINING_1",
        "includes": ["家庭套餐1份"],
        "itemName": "餐饮家庭套餐（城堡餐厅）",
        "itemType": "DINING",
        "location": "城堡餐厅",
        "quantity": 1,
        "usageRule": "到城堡餐厅收银机出示会员券核销",
        "bookingRule": null,
        "description": "原价464元城堡餐厅家庭套餐兑换券1张",
        "audienceText": "家庭",
        "itemTypeText": "餐饮",
        "usageRuleNote": null,
        "refProductCode": "20100073929",
        "fulfillmentType": "MEMBER_COUPON",
        "couponTemplateId": "HKP-PKG-1088-DINING-CASTLE",
        "fulfillmentTypeText": "支付成功发会员券，POS核销",
        "unitSettlePriceCent": 39000,
        "unitOriginalPriceCent": 46400,
        "gift": false
    },
    {
        "itemNo": "PKG_ITEM_TICKET_2",
        "includes": ["成人2日票×2", "儿童2日票×1"],
        "itemName": "指定日二日门票（2大1小）",
        "itemType": "TICKET",
        "location": "乐园主入口",
        "quantity": 1,
        "usageRule": "闸机扫订单主码入园",
        "bookingRule": "须提前1天购买",
        "description": "指定游玩日二日门票，订单主二维码",
        "audienceText": "成人×2,儿童×1",
        "itemTypeText": "门票",
        "usageRuleNote": null,
        "refProductCode": "HKP-PKG-SUMMER-FAM-2D",
        "fulfillmentType": "ZHIYOUBAO",
        "couponTemplateId": null,
        "fulfillmentTypeText": "智游宝出票，作为订单主二维码",
        "unitSettlePriceCent": 40000,
        "unitOriginalPriceCent": 72000,
        "gift": false
    },
    {
        "itemNo": "PKG_ITEM_PHOTO_3",
        "includes": ["亲子旅拍1份"],
        "itemName": "298元环球之旅亲子旅拍",
        "itemType": "PHOTO",
        "location": "旅拍门店",
        "quantity": 1,
        "usageRule": "旅拍门店收银机扫券核销",
        "bookingRule": "需提前1天预约",
        "description": "含VIP免排队、驾照、三张7寸照片、3个水晶框/1封面",
        "audienceText": "亲子",
        "itemTypeText": "旅拍",
        "usageRuleNote": null,
        "refProductCode": "11406073736",
        "fulfillmentType": "MEMBER_COUPON",
        "couponTemplateId": "HKP-PKG-1088-PHOTO-FAMILY",
        "fulfillmentTypeText": "支付成功发会员券，POS核销",
        "unitSettlePriceCent": 29800,
        "unitOriginalPriceCent": 29800,
        "gift": false
    },
    {
        "itemNo": "PKG_ITEM_FAST_PASS_4",
        "includes": ["速享核销3次"],
        "itemName": "80元速享卡（设备）",
        "itemType": "FAST_PASS",
        "location": "园内设备处",
        "quantity": 3,
        "usageRule": "工作人员用核销机扫主码，每次扣1次",
        "bookingRule": null,
        "description": "主码含3次设备速享核销，赠送不退款",
        "audienceText": "3次",
        "itemTypeText": "设备速享",
        "usageRuleNote": null,
        "refProductCode": "TICKET_WORLD_TOUR_ANGEL_FAST_PASS",
        "fulfillmentType": "APK",
        "couponTemplateId": null,
        "fulfillmentTypeText": "无需发券，扫主二维码核销",
        "unitSettlePriceCent": 0,
        "unitOriginalPriceCent": 8000,
        "gift": true
    },
    {
        "itemNo": "PKG_ITEM_MASCOT_5",
        "includes": ["见面会核销3次"],
        "itemName": "80元明星见面会（派对秀场）",
        "itemType": "MASCOT",
        "location": "派对秀场",
        "quantity": 3,
        "usageRule": "派对秀场工作人员扫主码核销",
        "bookingRule": null,
        "description": "主码含3次见面会核销，赠送不退款",
        "audienceText": "3次",
        "itemTypeText": "见面会",
        "usageRuleNote": null,
        "refProductCode": "HKP_MASCOT_CINNAMOROLL_MEET_202608",
        "fulfillmentType": "APK",
        "couponTemplateId": null,
        "fulfillmentTypeText": "无需发券，扫主二维码核销",
        "unitSettlePriceCent": 0,
        "unitOriginalPriceCent": 8000,
        "gift": true
    },
    {
        "itemNo": "PKG_ITEM_THEATER_6",
        "includes": ["剧场核销3次"],
        "itemName": "100元速享优惠卡（天使剧场）",
        "itemType": "THEATER",
        "location": "天使剧场",
        "quantity": 3,
        "usageRule": "天使剧场工作人员扫主码核销",
        "bookingRule": null,
        "description": "主码含3次剧场优惠核销，赠送不退款",
        "audienceText": "3次",
        "itemTypeText": "剧场",
        "usageRuleNote": null,
        "refProductCode": null,
        "fulfillmentType": "APK",
        "couponTemplateId": null,
        "fulfillmentTypeText": "无需发券，扫主二维码核销",
        "unitSettlePriceCent": 0,
        "unitOriginalPriceCent": 10000,
        "gift": true
    },
    {
        "itemNo": "PKG_ITEM_MALL_COUPON_7",
        "includes": ["60元商品抵扣券1张"],
        "itemName": "60元商品抵扣券（满300可用）",
        "itemType": "MALL_COUPON",
        "location": "园区商品店铺",
        "quantity": 1,
        "usageRule": "商品店铺收银机核销",
        "bookingRule": null,
        "description": "满300可用，是否叠加由店员现场判断，赠送不退款",
        "audienceText": "商品店铺",
        "itemTypeText": "商品券",
        "usageRuleNote": "满300和不叠加规则由店员人工判断，系统不校验",
        "refProductCode": null,
        "fulfillmentType": "MEMBER_COUPON",
        "couponTemplateId": "HKP-PKG-1088-MALL-60",
        "fulfillmentTypeText": "支付成功发会员券，POS核销",
        "unitSettlePriceCent": 0,
        "unitOriginalPriceCent": 6000,
        "gift": true
    }
]$json$::jsonb,
    updated_at = NOW()
WHERE product_code = 'HKP-PKG-FAMILY-1088';

-- <<< END V119__adjust_family_package_settle_and_gifts.sql


-- >>> [3/6] BEGIN V120__bind_family_package_shenda_goods.sql

-- 家庭套餐 1088：按深大商品编码维护餐饮/旅拍商品，供券核销使用，但不出现在小程序商城。
-- 餐饮：20100073929 餐饮家庭套餐（1088含）
-- 旅拍：11406073736 儿童驾照套餐二

WITH goods(
    goods_code,
    goods_name,
    goods_type,
    business_scene,
    sell_price_cent,
    barcode
) AS (
    VALUES
        ('20100073929', '餐饮家庭套餐（1088含）', 'DINING', 'COUPON', 0::bigint, '2010007392907'),
        ('11406073736', '儿童驾照套餐二', 'PHOTO', 'COUPON', 29800::bigint, '1140607373608')
)
INSERT INTO admin_shenda_goods_master (
    goods_code,
    goods_name,
    goods_type,
    external_fid,
    model,
    sell_price_cent,
    brand_name,
    business_scene,
    source_method,
    source_trace_id,
    raw_payload,
    pulled_at,
    operator_name,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
)
SELECT goods.goods_code,
       goods.goods_name,
       goods.goods_type,
       '',
       '',
       goods.sell_price_cent,
       '',
       goods.business_scene,
       'manual-family-package',
       'HKP-PKG-FAMILY-1088',
       jsonb_build_object(
           'GOODSCODE', goods.goods_code,
           'GOODSNAME', goods.goods_name,
           'BARCODE', goods.barcode,
           'source', 'family-package-1088'
       ),
       CURRENT_TIMESTAMP,
       '军令部',
       'system',
       'system',
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP,
       FALSE,
       0
  FROM goods
ON CONFLICT (goods_code) DO UPDATE SET
    goods_name = EXCLUDED.goods_name,
    goods_type = EXCLUDED.goods_type,
    sell_price_cent = EXCLUDED.sell_price_cent,
    business_scene = EXCLUDED.business_scene,
    source_method = EXCLUDED.source_method,
    source_trace_id = EXCLUDED.source_trace_id,
    raw_payload = EXCLUDED.raw_payload,
    pulled_at = CURRENT_TIMESTAMP,
    operator_name = EXCLUDED.operator_name,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_shenda_goods_master.version + 1;

WITH goods(
    goods_code,
    goods_name,
    subtitle,
    business_scope,
    sell_price_cent,
    barcode
) AS (
    VALUES
        ('20100073929', '餐饮家庭套餐（1088含）', '家庭套餐1088餐饮兑换商品，仅POS核销', 'marketing', 0::bigint, '2010007392907'),
        ('11406073736', '儿童驾照套餐二', '家庭套餐1088旅拍兑换商品，仅POS核销', 'marketing', 29800::bigint, '1140607373608')
)
INSERT INTO admin_mall_product (
    spu_id,
    product_code,
    title,
    subtitle,
    category_ids,
    brand_name,
    character_name,
    merchant_id,
    merchant_name,
    product_type,
    business_scope,
    linked_biz_id,
    linked_biz_title,
    linked_biz_rule_text,
    member_level_codes,
    points_price,
    shelf_status,
    health_flags,
    fulfillment_methods,
    tags,
    sales_text,
    min_price,
    max_price,
    market_min_price,
    market_max_price,
    sale_status,
    main_image_url,
    gallery_images,
    detail_images,
    detail_html,
    share_title,
    share_image_url,
    service_phone,
    param_groups,
    limit_per_order,
    limit_per_member,
    can_refund,
    can_after_sale,
    after_sale_rule,
    coupon_ids,
    promotion_text,
    recommend_product_ids,
    spec_groups,
    skus,
    shipping_rule,
    audit_records,
    ticket_product_codes,
    ticket_bundle_rules,
    publish_status,
    channels,
    operator_name,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
)
SELECT goods.goods_code,
       goods.goods_code,
       goods.goods_name,
       goods.subtitle,
       '[]'::jsonb,
       NULL,
       NULL,
       'shenda',
       '深大',
       'normal',
       goods.business_scope,
       goods.goods_code,
       goods.goods_name,
       '家庭套餐1088券核销商品，不在小程序商城展示',
       '[]'::jsonb,
       NULL,
       'partial',
       '["missingImage"]'::jsonb,
       '["none"]'::jsonb,
       '["家庭套餐1088","POS核销","不进商城"]'::jsonb,
       NULL,
       goods.sell_price_cent,
       goods.sell_price_cent,
       NULLIF(goods.sell_price_cent, 0),
       NULLIF(goods.sell_price_cent, 0),
       'offSale',
       NULL,
       '[]'::jsonb,
       '[]'::jsonb,
       '',
       NULL,
       NULL,
       NULL,
       jsonb_build_object(
           'shendaGoodsCode', goods.goods_code,
           'barcode', goods.barcode,
           'hiddenFromMall', 'true'
       ),
       1,
       NULL,
       TRUE,
       TRUE,
       '套餐兑换商品，仅线下POS核销，不在商城售卖。',
       '[]'::jsonb,
       NULL,
       '[]'::jsonb,
       '[]'::jsonb,
       jsonb_build_array(jsonb_build_object(
           'skuId', goods.goods_code,
           'skuCode', goods.goods_code,
           'optionIds', '{}'::jsonb,
           'skuText', '默认规格',
           'price', goods.sell_price_cent,
           'marketPrice', NULLIF(goods.sell_price_cent, 0),
           'stock', 0,
           'totalStock', 0,
           'soldStock', 0,
           'lockedStock', 0,
           'safetyStock', 0,
           'barcode', goods.barcode,
           'warehouseId', 'parkStore',
           'channel', 'offline',
           'saleStatus', 'offSale'
       )),
       '{"shippingMode":"none","freightAmount":0,"supportedRegionKeywords":[],"unsupportedRegionKeywords":[]}'::jsonb,
       '[]'::jsonb,
       '[]'::jsonb,
       '[]'::jsonb,
       'published',
       '["offline"]'::jsonb,
       '军令部',
       'system',
       'system',
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP,
       FALSE,
       0
  FROM goods
ON CONFLICT (product_code) DO UPDATE SET
    title = EXCLUDED.title,
    subtitle = EXCLUDED.subtitle,
    merchant_id = EXCLUDED.merchant_id,
    merchant_name = EXCLUDED.merchant_name,
    business_scope = EXCLUDED.business_scope,
    linked_biz_id = EXCLUDED.linked_biz_id,
    linked_biz_title = EXCLUDED.linked_biz_title,
    linked_biz_rule_text = EXCLUDED.linked_biz_rule_text,
    fulfillment_methods = EXCLUDED.fulfillment_methods,
    tags = EXCLUDED.tags,
    min_price = EXCLUDED.min_price,
    max_price = EXCLUDED.max_price,
    market_min_price = EXCLUDED.market_min_price,
    market_max_price = EXCLUDED.market_max_price,
    sale_status = 'offSale',
    param_groups = EXCLUDED.param_groups,
    after_sale_rule = EXCLUDED.after_sale_rule,
    skus = EXCLUDED.skus,
    shipping_rule = EXCLUDED.shipping_rule,
    publish_status = 'published',
    channels = '["offline"]'::jsonb,
    operator_name = EXCLUDED.operator_name,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_mall_product.version + 1;

WITH goods(
    goods_code,
    goods_name,
    sell_price_cent,
    barcode
) AS (
    VALUES
        ('20100073929', '餐饮家庭套餐（1088含）', 0::bigint, '2010007392907'),
        ('11406073736', '儿童驾照套餐二', 29800::bigint, '1140607373608')
)
INSERT INTO admin_mall_sku (
    spu_id,
    sku_id,
    sku_code,
    option_ids,
    sku_text,
    image_url,
    price,
    market_price,
    cost_price,
    stock,
    total_stock,
    sold_stock,
    locked_stock,
    safety_stock,
    barcode,
    warehouse_id,
    channel,
    sale_status,
    operator_name,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
)
SELECT goods.goods_code,
       goods.goods_code,
       goods.goods_code,
       '{}'::jsonb,
       '默认规格',
       NULL,
       goods.sell_price_cent,
       NULLIF(goods.sell_price_cent, 0),
       NULL,
       0,
       0,
       0,
       0,
       0,
       goods.barcode,
       'parkStore',
       'offline',
       'offSale',
       '军令部',
       'system',
       'system',
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP,
       FALSE,
       0
  FROM goods
ON CONFLICT (spu_id, sku_id) DO UPDATE SET
    sku_code = EXCLUDED.sku_code,
    sku_text = EXCLUDED.sku_text,
    price = EXCLUDED.price,
    market_price = EXCLUDED.market_price,
    barcode = EXCLUDED.barcode,
    channel = 'offline',
    sale_status = 'offSale',
    operator_name = EXCLUDED.operator_name,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_mall_sku.version + 1;

WITH coupon_goods(template_id, goods_code) AS (
    VALUES
        ('HKP-PKG-1088-DINING-CASTLE', '20100073929'),
        ('HKP-PKG-1088-PHOTO-FAMILY', '11406073736')
)
UPDATE admin_marketing_coupon_template target
   SET payload = jsonb_set(
                   jsonb_set(
                       jsonb_set(
                           jsonb_set(
                               jsonb_set(target.payload, '{applicableObjectIds}', jsonb_build_array(coupon_goods.goods_code), TRUE),
                               '{targetIds}',
                               jsonb_build_array(coupon_goods.goods_code),
                               TRUE
                           ),
                           '{targetScope}',
                           to_jsonb('ITEM'::text),
                           TRUE
                       ),
                       '{shendaGoodsCode}',
                       to_jsonb(coupon_goods.goods_code),
                       TRUE
                   ),
                   '{updatedAt}',
                   to_jsonb(to_char(CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI')),
                   TRUE
               ),
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM coupon_goods
 WHERE target.record_id = coupon_goods.template_id
   AND target.deleted = FALSE;

WITH coupon_goods(template_id, goods_code) AS (
    VALUES
        ('HKP-PKG-1088-DINING-CASTLE', '20100073929'),
        ('HKP-PKG-1088-PHOTO-FAMILY', '11406073736')
)
UPDATE promotion_coupon_template target
   SET target_scope = 'ITEM',
       target_ids = jsonb_build_array(coupon_goods.goods_code),
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM coupon_goods
 WHERE target.template_no = coupon_goods.template_id
   AND target.deleted = FALSE;

UPDATE admin_ticket_product
   SET package_items = (
           SELECT COALESCE(jsonb_agg(
                      CASE
                          WHEN item.elem ->> 'itemNo' = 'PKG_ITEM_DINING_1'
                              THEN jsonb_set(item.elem, '{refProductCode}', to_jsonb('20100073929'::text), TRUE)
                          WHEN item.elem ->> 'itemNo' = 'PKG_ITEM_PHOTO_3'
                              THEN jsonb_set(item.elem, '{refProductCode}', to_jsonb('11406073736'::text), TRUE)
                          ELSE item.elem
                      END
                      ORDER BY item.ordinality
                  ), package_items)
             FROM jsonb_array_elements(package_items) WITH ORDINALITY AS item(elem, ordinality)
       ),
       updated_at = CURRENT_TIMESTAMP
 WHERE product_code = 'HKP-PKG-FAMILY-1088';

-- <<< END V120__bind_family_package_shenda_goods.sql


-- >>> [4/6] BEGIN V121__family_package_dining_and_pos_item_details.sql

-- 家庭套餐餐饮明细按最终套餐结构落库，两个 POS 兑换券同步券明细。
-- 产品套餐子项用 includes + itemDetails，小程序和管理端都能读到分类明细。
-- 美元引用与 JSON 花括号分行，避免被当成占位符。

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

-- <<< END V121__family_package_dining_and_pos_item_details.sql


-- >>> [5/6] BEGIN V122__family_package_mascot_photo_coupon_detail.sql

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

-- <<< END V122__family_package_mascot_photo_coupon_detail.sql


-- >>> [6/6] BEGIN V123__remove_family_package_fast_pass_item.sql

-- 家庭套餐第四条设备速享卡已删除，目录只保留 6 个子项。

UPDATE admin_ticket_product
SET package_items = (
        SELECT COALESCE(jsonb_agg(item.elem ORDER BY item.ordinality), '[]'::jsonb)
          FROM jsonb_array_elements(package_items) WITH ORDINALITY AS item(elem, ordinality)
         WHERE item.elem ->> 'itemNo' IS DISTINCT FROM 'PKG_ITEM_FAST_PASS_4'
    ),
    updated_at = CURRENT_TIMESTAMP
WHERE product_code = 'HKP-PKG-FAMILY-1088';

-- <<< END V123__remove_family_package_fast_pass_item.sql
