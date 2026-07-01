WITH item_templates(item_no, template_no) AS (
    VALUES
        ('10201036917', 'KCOIN_EXCHANGE_10201036917'),
        ('10201036918', 'KCOIN_EXCHANGE_10201036918'),
        ('10201036921', 'KCOIN_EXCHANGE_10201036921'),
        ('10201036922', 'KCOIN_EXCHANGE_10201036922'),
        ('10301040080', 'KCOIN_EXCHANGE_10301040080'),
        ('10302040114', 'KCOIN_EXCHANGE_10302040114')
),
base_template AS (
    SELECT *
      FROM promotion_coupon_template
     WHERE template_no = 'KCOIN_GIFT_VOUCHER_20260625'
       AND deleted = FALSE
     LIMIT 1
),
exchange_items AS (
    SELECT item.item_no,
           item.item_name,
           item.stock_total,
           item.stock_available,
           template.template_no
      FROM crm_entry_config_item item
      JOIN item_templates template ON template.item_no = item.item_no
     WHERE item.item_type = 'EXCHANGE'
       AND item.deleted = FALSE
)
INSERT INTO promotion_coupon_template (
    template_no,
    template_name,
    scene_type,
    coupon_type,
    status,
    threshold_amount_cent,
    discount_amount_cent,
    discount_percent,
    max_discount_cent,
    target_scope,
    target_ids,
    mutual_group_code,
    stack_mode,
    holiday_available,
    issue_start_at,
    issue_end_at,
    valid_start_at,
    valid_end_at,
    total_stock,
    issued_stock,
    used_stock,
    per_user_limit,
    description,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version,
    validity_type,
    valid_days_after_claim,
    refund_return_policy
)
SELECT item.template_no,
       item.item_name || '兑换券',
       'MALL',
       'GIFT',
       'ENABLED',
       0,
       0,
       NULL,
       NULL,
       'ITEM',
       jsonb_build_array(item.item_no),
       base.mutual_group_code,
       COALESCE(base.stack_mode, 'STACKABLE'),
       COALESCE(base.holiday_available, TRUE),
       COALESCE(base.issue_start_at, CURRENT_TIMESTAMP - INTERVAL '1 day'),
       COALESCE(base.issue_end_at, '2026-12-31 23:59:59+08'::timestamptz),
       COALESCE(base.valid_start_at, CURRENT_TIMESTAMP - INTERVAL '1 day'),
       COALESCE(base.valid_end_at, '2026-12-31 23:59:59+08'::timestamptz),
       COALESCE(item.stock_total, base.total_stock),
       0,
       0,
       COALESCE(base.per_user_limit, 1),
       'K币兑换商品专属领取凭证：' || item.item_name,
       'system',
       'system',
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP,
       FALSE,
       0,
       COALESCE(base.validity_type, 'FIXED'),
       base.valid_days_after_claim,
       COALESCE(base.refund_return_policy, 'RETURN_ON_FULL_REFUND')
  FROM exchange_items item
  LEFT JOIN base_template base ON TRUE
ON CONFLICT (template_no) DO UPDATE SET
    template_name = EXCLUDED.template_name,
    scene_type = EXCLUDED.scene_type,
    coupon_type = EXCLUDED.coupon_type,
    status = EXCLUDED.status,
    threshold_amount_cent = EXCLUDED.threshold_amount_cent,
    discount_amount_cent = EXCLUDED.discount_amount_cent,
    discount_percent = EXCLUDED.discount_percent,
    max_discount_cent = EXCLUDED.max_discount_cent,
    target_scope = EXCLUDED.target_scope,
    target_ids = EXCLUDED.target_ids,
    mutual_group_code = EXCLUDED.mutual_group_code,
    stack_mode = EXCLUDED.stack_mode,
    holiday_available = EXCLUDED.holiday_available,
    issue_start_at = EXCLUDED.issue_start_at,
    issue_end_at = EXCLUDED.issue_end_at,
    valid_start_at = EXCLUDED.valid_start_at,
    valid_end_at = EXCLUDED.valid_end_at,
    total_stock = EXCLUDED.total_stock,
    per_user_limit = EXCLUDED.per_user_limit,
    description = EXCLUDED.description,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    validity_type = EXCLUDED.validity_type,
    valid_days_after_claim = EXCLUDED.valid_days_after_claim,
    refund_return_policy = EXCLUDED.refund_return_policy,
    version = promotion_coupon_template.version + 1;

WITH item_templates(item_no, template_no) AS (
    VALUES
        ('10201036917', 'KCOIN_EXCHANGE_10201036917'),
        ('10201036918', 'KCOIN_EXCHANGE_10201036918'),
        ('10201036921', 'KCOIN_EXCHANGE_10201036921'),
        ('10201036922', 'KCOIN_EXCHANGE_10201036922'),
        ('10301040080', 'KCOIN_EXCHANGE_10301040080'),
        ('10302040114', 'KCOIN_EXCHANGE_10302040114')
),
payloads AS (
    SELECT item.item_no,
           template.template_no,
           jsonb_set(
                   jsonb_set(
                           jsonb_set(
                                   jsonb_set(
                                           jsonb_set(
                                                   CASE
                                                       WHEN item.extra_payload IS NULL OR btrim(item.extra_payload) = ''
                                                           THEN '{}'::jsonb
                                                       ELSE item.extra_payload::jsonb
                                                   END,
                                                   '{couponTemplateId}',
                                                   to_jsonb(template.template_no),
                                                   TRUE
                                           ),
                                           '{exchangeCouponTemplateId}',
                                           to_jsonb(template.template_no),
                                           TRUE
                                   ),
                                   '{couponQuantity}',
                                   to_jsonb(1),
                                   TRUE
                           ),
                           '{sceneType}',
                           to_jsonb('MALL'::text),
                           TRUE
                   ),
                   '{businessType}',
                   to_jsonb('MALL'::text),
                   TRUE
           ) AS payload
      FROM crm_entry_config_item item
      JOIN item_templates template ON template.item_no = item.item_no
     WHERE item.item_type = 'EXCHANGE'
       AND item.deleted = FALSE
)
UPDATE crm_entry_config_item item
   SET extra_payload = payloads.payload::text,
       fulfillment_type = COALESCE(NULLIF(item.fulfillment_type, ''), 'voucher'),
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = item.version + 1
  FROM payloads
 WHERE item.item_no = payloads.item_no
   AND item.item_type = 'EXCHANGE'
   AND item.deleted = FALSE;

WITH item_templates(item_no, template_no) AS (
    VALUES
        ('10201036917', 'KCOIN_EXCHANGE_10201036917'),
        ('10201036918', 'KCOIN_EXCHANGE_10201036918'),
        ('10201036921', 'KCOIN_EXCHANGE_10201036921'),
        ('10201036922', 'KCOIN_EXCHANGE_10201036922'),
        ('10301040080', 'KCOIN_EXCHANGE_10301040080'),
        ('10302040114', 'KCOIN_EXCHANGE_10302040114')
),
exchange_coupons AS (
    SELECT coupon.coupon_instance_no,
           template.item_no,
           template.template_no,
           item.item_name,
           jsonb_set(
                   jsonb_set(
                           jsonb_set(
                                   jsonb_set(
                                           jsonb_set(
                                                   CASE
                                                       WHEN coupon.extra_payload IS NULL
                                                           THEN '{}'::jsonb
                                                       ELSE coupon.extra_payload
                                                   END,
                                                   '{couponTemplateId}',
                                                   to_jsonb(template.template_no),
                                                   TRUE
                                           ),
                                           '{exchangeCouponTemplateId}',
                                           to_jsonb(template.template_no),
                                           TRUE
                                   ),
                                   '{sceneType}',
                                   to_jsonb('MALL'::text),
                                   TRUE
                           ),
                           '{businessType}',
                           to_jsonb('MALL'::text),
                           TRUE
                   ),
                   '{itemName}',
                   to_jsonb(item.item_name),
                   TRUE
           ) AS payload
      FROM crm_member_coupon_instance coupon
      JOIN item_templates template
        ON coupon.extra_payload ->> 'itemNo' = template.item_no
      JOIN crm_entry_config_item item
        ON item.item_no = template.item_no
       AND item.item_type = 'EXCHANGE'
       AND item.deleted = FALSE
     WHERE coupon.issue_channel = 'EXCHANGE'
       AND coupon.template_no = 'KCOIN_GIFT_VOUCHER_20260625'
       AND coupon.coupon_status IN ('AVAILABLE', 'LOCKED')
       AND coupon.deleted = FALSE
)
UPDATE crm_member_coupon_instance coupon
   SET template_no = exchange_coupons.template_no,
       scene_type = 'MALL',
       extra_payload = exchange_coupons.payload,
       updated_at = CURRENT_TIMESTAMP,
       version = coupon.version + 1
  FROM exchange_coupons
 WHERE coupon.coupon_instance_no = exchange_coupons.coupon_instance_no
   AND coupon.deleted = FALSE;

WITH item_templates(item_no, template_no) AS (
    VALUES
        ('10201036917', 'KCOIN_EXCHANGE_10201036917'),
        ('10201036918', 'KCOIN_EXCHANGE_10201036918'),
        ('10201036921', 'KCOIN_EXCHANGE_10201036921'),
        ('10201036922', 'KCOIN_EXCHANGE_10201036922'),
        ('10301040080', 'KCOIN_EXCHANGE_10301040080'),
        ('10302040114', 'KCOIN_EXCHANGE_10302040114')
),
exchange_coupons AS (
    SELECT coupon.coupon_instance_no,
           template.template_no,
           item.item_name
      FROM crm_member_coupon_instance coupon
      JOIN item_templates template
        ON coupon.extra_payload ->> 'itemNo' = template.item_no
      JOIN crm_entry_config_item item
        ON item.item_no = template.item_no
       AND item.item_type = 'EXCHANGE'
       AND item.deleted = FALSE
     WHERE coupon.issue_channel = 'EXCHANGE'
       AND coupon.coupon_status IN ('AVAILABLE', 'LOCKED')
       AND coupon.deleted = FALSE
)
UPDATE promotion_member_coupon coupon
   SET template_no = exchange_coupons.template_no,
       scene_type = 'MALL',
       source = 'kcoin',
       source_name = 'K 币兑换-' || exchange_coupons.item_name,
       updated_at = CURRENT_TIMESTAMP,
       version = coupon.version + 1
  FROM exchange_coupons
 WHERE coupon.coupon_no = exchange_coupons.coupon_instance_no
   AND coupon.coupon_status IN ('AVAILABLE', 'LOCKED');
