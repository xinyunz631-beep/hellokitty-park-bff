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
