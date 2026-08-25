-- 家庭套餐见面会/剧场：APK 主码核销 → 本地快速通子项码；新增剧场商品类型与参照商品。

ALTER TABLE admin_ticket_product
    DROP CONSTRAINT IF EXISTS ck_admin_ticket_product_type;

ALTER TABLE admin_ticket_product
    ADD CONSTRAINT ck_admin_ticket_product_type
        CHECK (product_type IN (
            'singleDay',
            'sameDay',
            'doubleDay',
            'annualPass',
            'combo',
            'night',
            'channel',
            'monthPass',
            'activityPass',
            'multiUseCard',
            'fastPass',
            'mascot',
            'theater',
            'package'
        ));

COMMENT ON COLUMN admin_ticket_product.product_type IS
    '票务商品类型：singleDay=单日门票/sameDay=当日票/doubleDay=双日票/annualPass=年卡/combo=套票/night=夜场票/channel=渠道票/monthPass=月卡/activityPass=活动卡/multiUseCard=次卡/fastPass=快速通/mascot=明星见面会/theater=剧场/package=跨业态套餐';

INSERT INTO admin_ticket_product (
    product_code,
    title,
    subtitle,
    product_type,
    category_section,
    admission_mode,
    capacity_mode,
    cover_images,
    tags,
    badge_text,
    min_price,
    max_price,
    stock_mode,
    sale_start_at,
    sale_end_at,
    visit_start_at,
    visit_end_at,
    blackout_dates,
    entry_address,
    service_phone,
    notice,
    refund_rule,
    offline_sale_enabled,
    offline_issue_mode,
    pos_terminal_scope,
    gate_device_scope,
    verification_channels,
    id_card_verification_required,
    member_code_verification_required,
    manual_fallback_enabled,
    addons,
    audit_records,
    sku_rules,
    publish_status,
    channels,
    effective_at,
    expired_at,
    operator_name,
    created_by,
    updated_by,
    deleted,
    version,
    daily_sale_start_time,
    daily_sale_end_time,
    entry_time_text,
    fulfillment_type,
    real_name_required,
    required_fields,
    traveler_slot_mode,
    verification_methods,
    entry_methods,
    usage_instruction_html,
    card_rule,
    sort_order,
    classify_name,
    package_items
)
SELECT
    'HKP_THEATER_ANGEL_SPEED_202608',
    '天使剧场速享优惠卡',
    '家庭套餐剧场赠品参照商品，本地快速通出码',
    'theater',
    'theater',
    src.admission_mode,
    src.capacity_mode,
    '[]'::jsonb,
    '["剧场","快速通"]'::jsonb,
    '剧场',
    10000,
    10000,
    src.stock_mode,
    TIMESTAMP WITH TIME ZONE '2026-08-25 00:00:00+08',
    TIMESTAMP WITH TIME ZONE '2026-12-31 23:59:59+08',
    DATE '2026-08-25',
    DATE '2026-12-31',
    '[]'::jsonb,
    '天使剧场',
    src.service_phone,
    '套餐赠送剧场速享，订单详情扫子项二维码核销，每次扣 1 次。',
    '赠品不退款',
    FALSE,
    src.offline_issue_mode,
    '[]'::jsonb,
    '[]'::jsonb,
    '["APK"]'::jsonb,
    FALSE,
    FALSE,
    TRUE,
    '[]'::jsonb,
    '[]'::jsonb,
    jsonb_build_array(
        jsonb_build_object(
            'id', 'HKP_THEATER_ANGEL_SPEED_202608_standard',
            'name', '标准票',
            'dayMode', NULL,
            'audience', '剧场观演游客',
            'basePrice', 10000,
            'productId', 'HKP_THEATER_ANGEL_SPEED_202608',
            'refundRule', '赠品不退款',
            'marketPrice', 10000,
            'maxQuantity', 4,
            'minQuantity', 1,
            'variantCode', 'HKP_THEATER_ANGEL_SPEED_202608_standard',
            'travelerRoles', jsonb_build_array('adult'),
            'mobileRequired', FALSE,
            'requiredFields', '[]'::jsonb,
            'travelerSlotMode', 'noRealName',
            'qualificationRule', '适用于天使剧场速享核销。',
            'packageComposition', NULL,
            'packagePersonCount', NULL,
            'verificationMethod', 'ticketCode',
            'zhiyoubaoGoodsCode', NULL,
            'certificateRequired', FALSE,
            'offlineIdentityRequired', FALSE
        )
    ),
    'published',
    '[]'::jsonb,
    TIMESTAMP WITH TIME ZONE '2026-08-25 00:00:00+08',
    TIMESTAMP WITH TIME ZONE '2026-12-31 23:59:59+08',
    'system',
    'system',
    'system',
    FALSE,
    0,
    '00:00',
    '23:59',
    '全天',
    'LOCAL_FAST_PASS_VOUCHER',
    FALSE,
    '[]'::jsonb,
    'noRealName',
    '["QR_CODE"]'::jsonb,
    '["QR_CODE"]'::jsonb,
    '<p>打开订单详情中的剧场子项二维码，由天使剧场工作人员扫码核销，每次扣 1 次。</p>',
    '{}'::jsonb,
    80,
    '剧场',
    '[]'::jsonb
FROM admin_ticket_product src
WHERE src.product_code = 'HKP_MASCOT_CINNAMOROLL_MEET_202608'
  AND NOT EXISTS (
        SELECT 1
          FROM admin_ticket_product existing
         WHERE existing.product_code = 'HKP_THEATER_ANGEL_SPEED_202608'
    );

UPDATE admin_ticket_product
SET package_items = (
        SELECT COALESCE(jsonb_agg(
            CASE
                WHEN item.elem ->> 'itemNo' = 'PKG_ITEM_MASCOT_5' THEN
                    item.elem || jsonb_build_object(
                        'fulfillmentType', 'LOCAL_FAST_PASS',
                        'fulfillmentTypeText', '本地快速通出码，APK 扫子项二维码核销',
                        'usageRule', '订单详情打开见面会子项二维码，派对秀场工作人员扫码核销，每次扣1次',
                        'description', '本地快速通码含见面会核销3次，赠送不退款；含明星见面会合影券一张，仅限三人一起合影，可参考节目单任选一场',
                        'refProductCode', 'HKP_MASCOT_CINNAMOROLL_MEET_202608'
                    )
                WHEN item.elem ->> 'itemNo' = 'PKG_ITEM_THEATER_6' THEN
                    item.elem || jsonb_build_object(
                        'fulfillmentType', 'LOCAL_FAST_PASS',
                        'fulfillmentTypeText', '本地快速通出码，APK 扫子项二维码核销',
                        'usageRule', '订单详情打开剧场子项二维码，天使剧场工作人员扫码核销，每次扣1次',
                        'description', '本地快速通码含剧场优惠核销3次，赠送不退款',
                        'refProductCode', 'HKP_THEATER_ANGEL_SPEED_202608'
                    )
                ELSE item.elem
            END
            ORDER BY item.ordinality
        ), '[]'::jsonb)
          FROM jsonb_array_elements(package_items) WITH ORDINALITY AS item(elem, ordinality)
    ),
    updated_at = CURRENT_TIMESTAMP,
    updated_by = COALESCE(updated_by, 'system')
WHERE product_code = 'HKP-PKG-FAMILY-1088';
