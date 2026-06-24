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
    created_at,
    updated_at,
    deleted,
    version
) VALUES
    (
        'TICKET_PENDING_NIGHT_SHOW_202606',
        '夜场城堡秀通票',
        '16:00后入园，含城堡秀观看权益',
        'night',
        'limitedOffer',
        'timeSlot',
        'limited',
        $json$
        [
          {
            "id": "TICKET_PENDING_NIGHT_SHOW_202606_cover_001",
            "url": "https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_adult.jpg",
            "alt": "夜场城堡秀通票主图",
            "sortOrder": 1
          }
        ]
        $json$::jsonb,
        '["夜场","演出","待审核"]'::jsonb,
        '待审',
        19900,
        25900,
        'daily',
        '2026-06-24 12:00+08',
        '2026-08-31 21:00+08',
        DATE '2026-06-28',
        DATE '2026-08-31',
        '[]'::jsonb,
        '乐园东门夜场入口',
        '400-668-2026',
        '<p>适用于夜场开放日16:00后入园，入园后按现场演出区域动线游玩。</p>',
        '<p>演出开始前2小时停止退改，已核销订单不可退。</p>',
        TRUE,
        'onsiteTicket',
        '["东门夜场窗口"]'::jsonb,
        '["东门夜场闸机","城堡广场扫码点"]'::jsonb,
        '["ticketCode","idCard","scanner","manual"]'::jsonb,
        TRUE,
        FALSE,
        TRUE,
        $json$
        [
          {
            "id": "addon_night_parking",
            "addonType": "parking",
            "addonObjectId": "parking_night_2026",
            "addonObjectName": "夜场停车券",
            "defaultQuantity": 0,
            "minQuantity": 0,
            "maxQuantity": 1,
            "requiresBaseTicket": true,
            "displayScenes": ["checkout","orderDetail"]
          }
        ]
        $json$::jsonb,
        $json$
        [
          {
            "id": "ticket_pending_night_001",
            "action": "提交审核",
            "operator": "票务运营",
            "operatedAt": "2026-06-21 16:20",
            "remark": "夜场库存和时段策略待复核"
          }
        ]
        $json$::jsonb,
        $json$
        [
          {
            "id": "sku_pending_night_show_standard",
            "productId": "TICKET_PENDING_NIGHT_SHOW_202606",
            "variantCode": "NIGHT_SHOW_STD",
            "name": "夜场标准票",
            "audience": "普通游客",
            "basePrice": 19900,
            "marketPrice": 25900,
            "minQuantity": 1,
            "maxQuantity": 4,
            "travelerSlotMode": "singleTraveler",
            "travelerRoles": ["adult"],
            "requiredFields": ["travelerName","travelerPhone","travelerIdCard"],
            "mobileRequired": true,
            "certificateRequired": true,
            "qualificationRule": "一人一证一票",
            "verificationMethod": "scanner",
            "offlineIdentityRequired": true,
            "refundRule": "按单张票退改",
            "zhiyoubaoGoodsCode": "PST20141126001201"
          }
        ]
        $json$::jsonb,
        'pendingReview',
        '["miniProgram","offline"]'::jsonb,
        '2026-06-24 12:00+08',
        '2026-08-31 21:00+08',
        '票务运营',
        'ops-seed',
        'ops-seed',
        '2026-06-21 16:20+08',
        '2026-06-21 16:20+08',
        FALSE,
        0
    ),
    (
        'TICKET_PENDING_FIREWORKS_FAMILY_202606',
        '烟花夜亲子票',
        '夜场烟花秀专场，亲子家庭优先入园',
        'night',
        'limitedOffer',
        'timeSlot',
        'limited',
        $json$
        [
          {
            "id": "TICKET_PENDING_FIREWORKS_FAMILY_202606_cover_001",
            "url": "https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_family.jpg",
            "alt": "烟花夜亲子票主图",
            "sortOrder": 1
          }
        ]
        $json$::jsonb,
        '["夜场","烟花秀","亲子"]'::jsonb,
        '待审',
        29900,
        39900,
        'daily',
        '2026-06-28 12:00+08',
        '2026-09-15 21:00+08',
        DATE '2026-06-28',
        DATE '2026-09-15',
        '[]'::jsonb,
        '乐园北门夜场入口',
        '400-668-2026',
        '<p>适用于烟花夜开放日17:00后入园，含亲子烟花秀观看权益。</p>',
        '<p>演出开始前4小时停止退改，已核销订单不可退。</p>',
        TRUE,
        'onsiteTicket',
        '["北门夜场窗口"]'::jsonb,
        '["北门夜场闸机","烟花广场扫码点"]'::jsonb,
        '["ticketCode","memberCode","idCard","scanner","manual"]'::jsonb,
        TRUE,
        TRUE,
        TRUE,
        $json$
        [
          {
            "id": "addon_fireworks_dinner",
            "addonType": "coupon",
            "addonObjectId": "coupon_summer_night_001",
            "addonObjectName": "夏夜巡游餐饮礼券",
            "defaultQuantity": 0,
            "minQuantity": 0,
            "maxQuantity": 1,
            "requiresBaseTicket": true,
            "displayScenes": ["checkout"]
          }
        ]
        $json$::jsonb,
        $json$
        [
          {
            "id": "ticket_pending_fireworks_001",
            "action": "提交审核",
            "operator": "票务运营",
            "operatedAt": "2026-06-21 16:28",
            "remark": "等待三方票种编码和夜场库存复核"
          }
        ]
        $json$::jsonb,
        $json$
        [
          {
            "id": "sku_pending_fireworks_family_standard",
            "productId": "TICKET_PENDING_FIREWORKS_FAMILY_202606",
            "variantCode": "FIREWORKS_FAMILY_STD",
            "name": "烟花夜亲子标准票",
            "audience": "亲子家庭",
            "basePrice": 29900,
            "marketPrice": 39900,
            "minQuantity": 1,
            "maxQuantity": 4,
            "travelerSlotMode": "adultChildPair",
            "travelerRoles": ["adult","child"],
            "requiredFields": ["travelerName","travelerPhone","travelerIdCard","childAge"],
            "mobileRequired": true,
            "certificateRequired": true,
            "qualificationRule": "儿童年龄需在3至12周岁",
            "verificationMethod": "memberCode",
            "offlineIdentityRequired": true,
            "refundRule": "按单张票退改",
            "zhiyoubaoGoodsCode": "PST20141126001202"
          }
        ]
        $json$::jsonb,
        'pendingReview',
        '["miniProgram","offline"]'::jsonb,
        '2026-06-28 12:00+08',
        '2026-09-15 21:00+08',
        '票务运营',
        'ops-seed',
        'ops-seed',
        '2026-06-21 16:28+08',
        '2026-06-21 16:28+08',
        FALSE,
        0
    ),
    (
        'TICKET_PENDING_FASTPASS_CASTLE_202606',
        '城堡巡游快速通',
        '热门时段快速通道入场，减少现场排队',
        'fastPass',
        'fastPass',
        'dateOnly',
        'limited',
        $json$
        [
          {
            "id": "TICKET_PENDING_FASTPASS_CASTLE_202606_cover_001",
            "url": "https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_child.jpg",
            "alt": "城堡巡游快速通主图",
            "sortOrder": 1
          }
        ]
        $json$::jsonb,
        '["快速通","热门项目","待审核"]'::jsonb,
        '快速通',
        4800,
        6800,
        'daily',
        '2026-06-25 09:00+08',
        '2026-12-31 23:59+08',
        DATE '2026-06-25',
        DATE '2026-12-31',
        '[]'::jsonb,
        '城堡巡游项目入口',
        '400-668-2026',
        '<p>适用于城堡巡游热门时段，快速通游客可走专属核验通道。</p>',
        '<p>未核销且游玩日前一天18:00前可退，已核销不可退。</p>',
        TRUE,
        'onlineExchange',
        '["南门售票窗口","亲子服务中心"]'::jsonb,
        '["城堡巡游快速通核验点"]'::jsonb,
        '["ticketCode","idCard","scanner","manual"]'::jsonb,
        TRUE,
        FALSE,
        TRUE,
        '[]'::jsonb,
        $json$
        [
          {
            "id": "ticket_pending_fastpass_001",
            "action": "提交审核",
            "operator": "票务运营",
            "operatedAt": "2026-06-21 16:35",
            "remark": "等待快速通时段容量和现场闸机资源复核"
          }
        ]
        $json$::jsonb,
        $json$
        [
          {
            "id": "sku_pending_fastpass_castle_standard",
            "productId": "TICKET_PENDING_FASTPASS_CASTLE_202606",
            "variantCode": "FASTPASS_CASTLE_STD",
            "name": "城堡巡游快速通标准票",
            "audience": "城堡巡游客群",
            "basePrice": 4800,
            "marketPrice": 6800,
            "minQuantity": 1,
            "maxQuantity": 4,
            "travelerSlotMode": "singleTraveler",
            "travelerRoles": ["adult"],
            "requiredFields": ["travelerName","travelerPhone","travelerIdCard"],
            "mobileRequired": true,
            "certificateRequired": true,
            "qualificationRule": "按景区快速通使用规则购买",
            "verificationMethod": "idCard",
            "offlineIdentityRequired": true,
            "refundRule": "按乐园票务退改规则处理",
            "zhiyoubaoGoodsCode": "PST20141126001203"
          }
        ]
        $json$::jsonb,
        'pendingReview',
        '["miniProgram"]'::jsonb,
        '2026-06-25 09:00+08',
        '2026-12-31 23:59+08',
        '票务运营',
        'ops-seed',
        'ops-seed',
        '2026-06-21 16:35+08',
        '2026-06-21 16:35+08',
        FALSE,
        0
    )
ON CONFLICT (product_code) DO UPDATE SET
    title = EXCLUDED.title,
    subtitle = EXCLUDED.subtitle,
    product_type = EXCLUDED.product_type,
    category_section = EXCLUDED.category_section,
    admission_mode = EXCLUDED.admission_mode,
    capacity_mode = EXCLUDED.capacity_mode,
    cover_images = EXCLUDED.cover_images,
    tags = EXCLUDED.tags,
    badge_text = EXCLUDED.badge_text,
    min_price = EXCLUDED.min_price,
    max_price = EXCLUDED.max_price,
    stock_mode = EXCLUDED.stock_mode,
    sale_start_at = EXCLUDED.sale_start_at,
    sale_end_at = EXCLUDED.sale_end_at,
    visit_start_at = EXCLUDED.visit_start_at,
    visit_end_at = EXCLUDED.visit_end_at,
    blackout_dates = EXCLUDED.blackout_dates,
    entry_address = EXCLUDED.entry_address,
    service_phone = EXCLUDED.service_phone,
    notice = EXCLUDED.notice,
    refund_rule = EXCLUDED.refund_rule,
    offline_sale_enabled = EXCLUDED.offline_sale_enabled,
    offline_issue_mode = EXCLUDED.offline_issue_mode,
    pos_terminal_scope = EXCLUDED.pos_terminal_scope,
    gate_device_scope = EXCLUDED.gate_device_scope,
    verification_channels = EXCLUDED.verification_channels,
    id_card_verification_required = EXCLUDED.id_card_verification_required,
    member_code_verification_required = EXCLUDED.member_code_verification_required,
    manual_fallback_enabled = EXCLUDED.manual_fallback_enabled,
    addons = EXCLUDED.addons,
    audit_records = EXCLUDED.audit_records,
    sku_rules = EXCLUDED.sku_rules,
    publish_status = EXCLUDED.publish_status,
    channels = EXCLUDED.channels,
    effective_at = EXCLUDED.effective_at,
    expired_at = EXCLUDED.expired_at,
    operator_name = EXCLUDED.operator_name,
    updated_by = EXCLUDED.updated_by,
    updated_at = EXCLUDED.updated_at,
    deleted = FALSE,
    version = admin_ticket_product.version + 1;
