UPDATE crm_entry_config_item
   SET tag_text = CASE
           WHEN item_type = 'EXCHANGE' THEN 'K币兑换'
           WHEN item_type = 'COUPON'
                AND COALESCE(NULLIF(extra_payload, ''), '{}')::jsonb ? 'exchangeCode' THEN '券码兑换'
           WHEN item_type = 'COUPON' THEN '会员专享'
           ELSE tag_text
       END,
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE deleted = FALSE
   AND item_type IN ('COUPON', 'EXCHANGE');

INSERT INTO crm_entry_config_item (
    item_no,
    item_type,
    item_name,
    subtitle,
    image_url,
    share_image_url,
    link_type,
    link_target,
    price_cent,
    original_price_cent,
    points_cost,
    original_points_cost,
    stock_total,
    stock_available,
    exchanged_count,
    limit_per_member,
    fulfillment_type,
    target_member_level_codes,
    badge_text,
    tag_text,
    sort_order,
    rule_items,
    extra_payload,
    detail_html,
    description,
    status,
    publish_status,
    channels,
    start_at,
    end_at,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
) VALUES (
    'COUPON_CODE_REDEEM',
    'COUPON',
    '券码兑换',
    '输入券码兑换会员专属券',
    'https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg',
    NULL,
    'PAGE',
    '/pages/coupon/redeem',
    0,
    0,
    NULL,
    NULL,
    NULL,
    NULL,
    0,
    1,
    'couponCode',
    '[]'::jsonb,
    '券码',
    '券码兑换',
    80,
    '[]'::jsonb,
    '{"couponType":"CODE_REDEEM","exchangeCode":true,"buttonText":"去兑换"}',
    NULL,
    '领券中心券码兑换入口',
    'ENABLED',
    'published',
    '["miniProgram"]'::jsonb,
    CURRENT_TIMESTAMP - INTERVAL '1 day',
    CURRENT_TIMESTAMP + INTERVAL '180 day',
    'system',
    'system',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    FALSE,
    0
)
ON CONFLICT (item_no) DO UPDATE SET
    item_type = EXCLUDED.item_type,
    item_name = EXCLUDED.item_name,
    subtitle = EXCLUDED.subtitle,
    image_url = EXCLUDED.image_url,
    share_image_url = EXCLUDED.share_image_url,
    link_type = EXCLUDED.link_type,
    link_target = EXCLUDED.link_target,
    price_cent = EXCLUDED.price_cent,
    original_price_cent = EXCLUDED.original_price_cent,
    points_cost = EXCLUDED.points_cost,
    original_points_cost = EXCLUDED.original_points_cost,
    stock_total = EXCLUDED.stock_total,
    stock_available = EXCLUDED.stock_available,
    exchanged_count = EXCLUDED.exchanged_count,
    limit_per_member = EXCLUDED.limit_per_member,
    fulfillment_type = EXCLUDED.fulfillment_type,
    target_member_level_codes = EXCLUDED.target_member_level_codes,
    badge_text = EXCLUDED.badge_text,
    tag_text = EXCLUDED.tag_text,
    sort_order = EXCLUDED.sort_order,
    rule_items = EXCLUDED.rule_items,
    extra_payload = EXCLUDED.extra_payload,
    detail_html = EXCLUDED.detail_html,
    description = EXCLUDED.description,
    status = EXCLUDED.status,
    publish_status = EXCLUDED.publish_status,
    channels = EXCLUDED.channels,
    start_at = EXCLUDED.start_at,
    end_at = EXCLUDED.end_at,
    updated_by = EXCLUDED.updated_by,
    updated_at = EXCLUDED.updated_at,
    deleted = FALSE,
    version = crm_entry_config_item.version + 1;

WITH benefit_seed(
    benefit_no,
    level_code,
    benefit_type,
    benefit_title,
    benefit_summary,
    highlight_text,
    sort_order,
    description
) AS (
    VALUES
        ('BENEFIT_L1_SHOPPING', 'L1', 'SHOPPING', '购物特权', '线上官方商城及园内商店消费享 9.8 折', '9.8折', 100, '部分店铺/商品不享受权益：园外进口超市、安吉印象、园内拍照点及贴有非会员商品标签的商品'),
        ('BENEFIT_L2_SHOPPING', 'L2', 'SHOPPING', '购物特权', '线上官方商城及园内商店消费享 9.2 折', '9.2折', 100, '部分店铺/商品不享受权益：园外进口超市、安吉印象、园内拍照点及贴有非会员商品标签的商品'),
        ('BENEFIT_L3_SHOPPING', 'L3', 'SHOPPING', '购物特权', '线上官方商城及园内商店消费享 8.8 折', '8.8折', 100, '部分店铺/商品不享受权益：园外进口超市、安吉印象、园内拍照点及贴有非会员商品标签的商品'),
        ('BENEFIT_L1_DINING', 'L1', 'DINING', '美食特权', '园内餐厅及小食店铺消费享 9.5 折', '9.5折', 90, '部分餐厅不享受权益：竹间日本料理餐厅、风铃餐厅'),
        ('BENEFIT_L2_DINING', 'L2', 'DINING', '美食特权', '园内餐厅及小食店铺消费享 8.5 折', '8.5折', 90, '部分餐厅不享受权益：竹间日本料理餐厅、风铃餐厅'),
        ('BENEFIT_L3_DINING', 'L3', 'DINING', '美食特权', '园内餐厅及小食店铺消费享 8 折', '8折', 90, '部分餐厅不享受权益：竹间日本料理餐厅、风铃餐厅')
)
INSERT INTO crm_member_benefit (
    benefit_no,
    level_code,
    target_level_codes,
    benefit_type,
    benefit_title,
    benefit_summary,
    icon_url,
    highlight_text,
    sort_order,
    description,
    linked_coupon_template_ids,
    linked_object_ids,
    claim_mode,
    quota_per_member,
    reset_period,
    usage_window_days,
    status,
    publish_status,
    channels,
    effective_at,
    expired_at,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
)
SELECT seed.benefit_no,
       seed.level_code,
       jsonb_build_array(seed.level_code),
       seed.benefit_type,
       seed.benefit_title,
       seed.benefit_summary,
       '',
       seed.highlight_text,
       seed.sort_order,
       seed.description,
       '[]'::jsonb,
       '[]'::jsonb,
       'autoIssue',
       NULL,
       'once',
       NULL,
       'ENABLED',
       'published',
       '["miniProgram"]'::jsonb,
       CURRENT_TIMESTAMP - INTERVAL '1 day',
       NULL,
       'system',
       'system',
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP,
       FALSE,
       0
  FROM benefit_seed seed
ON CONFLICT (benefit_no) DO UPDATE SET
    level_code = EXCLUDED.level_code,
    target_level_codes = EXCLUDED.target_level_codes,
    benefit_type = EXCLUDED.benefit_type,
    benefit_title = EXCLUDED.benefit_title,
    benefit_summary = EXCLUDED.benefit_summary,
    highlight_text = EXCLUDED.highlight_text,
    sort_order = EXCLUDED.sort_order,
    description = EXCLUDED.description,
    linked_coupon_template_ids = COALESCE(crm_member_benefit.linked_coupon_template_ids, '[]'::jsonb),
    linked_object_ids = COALESCE(crm_member_benefit.linked_object_ids, '[]'::jsonb),
    claim_mode = EXCLUDED.claim_mode,
    reset_period = EXCLUDED.reset_period,
    status = EXCLUDED.status,
    publish_status = EXCLUDED.publish_status,
    channels = EXCLUDED.channels,
    effective_at = COALESCE(crm_member_benefit.effective_at, EXCLUDED.effective_at),
    updated_by = EXCLUDED.updated_by,
    updated_at = EXCLUDED.updated_at,
    deleted = FALSE,
    version = crm_member_benefit.version + 1;

UPDATE crm_member_level_rule
   SET linked_benefit_nos = CASE level_code
           WHEN 'L1' THEN '["BENEFIT_L1_SHOPPING","BENEFIT_L1_DINING","BENEFIT_L1_BIRTHDAY","BENEFIT_L1_ACTIVITY"]'::jsonb
           WHEN 'L2' THEN '["BENEFIT_L2_SHOPPING","BENEFIT_L2_DINING"]'::jsonb
           WHEN 'L3' THEN '["BENEFIT_L3_SHOPPING","BENEFIT_L3_DINING"]'::jsonb
           ELSE linked_benefit_nos
       END,
       publish_status = COALESCE(publish_status, 'published'),
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE deleted = FALSE
   AND level_code IN ('L1', 'L2', 'L3');

UPDATE admin_member_scheme
   SET growth_policy = COALESCE(growth_policy, '{}'::jsonb)
           || jsonb_build_object(
               'description', '成长值按票务、酒店、商城消费和入园行为累计。',
               'linkedGrowthSchemeId', COALESCE(NULLIF(growth_policy ->> 'linkedGrowthSchemeId', ''), 'growth_default_trade')
           ),
       points_policy = COALESCE(points_policy, '{}'::jsonb)
           || jsonb_build_object(
               'description', '积分按实付金额累计，退单后回退。',
               'pointsMultiplier', COALESCE(NULLIF(points_policy ->> 'pointsMultiplier', '')::numeric, 1)
           ),
       downgrade_policy = COALESCE(NULLIF(downgrade_policy, ''), 'retain'),
       benefit_grant_policy = COALESCE(NULLIF(benefit_grant_policy, ''), 'autoIssue'),
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE deleted = FALSE
   AND scheme_id = 'member_default_scheme';

CREATE INDEX IF NOT EXISTS idx_admin_member_profile_operation_adjust_level_member
    ON admin_member_profile_operation_log (member_no)
 WHERE operation_type = 'adjustLevel';

INSERT INTO admin_member_profile_operation_log (
    operation_no,
    member_no,
    operation_type,
    payload,
    reason,
    remark,
    operator_name,
    created_at
)
SELECT 'MEMBER_LEVEL_INIT_' || md5(profile.member_no),
       profile.member_no,
       'adjustLevel',
       jsonb_build_object(
           'targetLevelCode', profile.level_code,
           'targetLevelName', COALESCE(level_rule.level_name, profile.level_code),
           'memberSchemeId', profile.member_scheme_id,
           'memberSchemeName', profile.member_scheme_name,
           'operationType', 'initialLevel'
       ),
       '会员注册初始化等级',
       '历史会员补齐初始等级记录',
       'system',
       COALESCE(profile.registered_at, profile.created_at, CURRENT_TIMESTAMP)
  FROM crm_member_profile profile
  LEFT JOIN crm_member_level_rule level_rule
    ON level_rule.level_code = profile.level_code
   AND level_rule.deleted = FALSE
  LEFT JOIN admin_member_profile_operation_log existing_level_log
    ON existing_level_log.member_no = profile.member_no
   AND existing_level_log.operation_type = 'adjustLevel'
 WHERE profile.deleted = FALSE
   AND profile.level_code IS NOT NULL
   AND existing_level_log.id IS NULL
ON CONFLICT (operation_no) DO NOTHING;
