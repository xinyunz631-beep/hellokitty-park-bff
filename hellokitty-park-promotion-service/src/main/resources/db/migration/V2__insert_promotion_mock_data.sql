INSERT INTO promotion_activity (
    activity_no, scene_type, activity_type, activity_name, description, priority, mutual_group_code,
    stack_mode, discount_method, threshold_amount_cent, discount_amount_cent, discount_percent,
    max_discount_cent, target_scope, target_ids, rule_expression, rule_script_key,
    start_at, end_at, created_by
) VALUES
(
    'ACT_TICKET_EARLY_BIRD', 'TICKET', 'ITEM_DISCOUNT', '门票早鸟九折',
    '入园日前提前购票可享早鸟价，和会员价、特价互斥',
    100, 'TICKET_PRICE', 'STACKABLE', 'PERCENT', 0, 0, 90.00,
    8000, 'ITEM', '["TICKET"]'::jsonb,
    '{"daysBeforeVisit": 3}'::jsonb, 'ticket-early-bird',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '90 day', 'system'
),
(
    'ACT_TICKET_FAMILY_PACKAGE', 'TICKET', 'PACKAGE', '亲子套票立减30元',
    '成人票加儿童票组合购买立减30元',
    90, 'TICKET_PACKAGE', 'STACKABLE', 'AMOUNT', 0, 3000, NULL,
    3000, 'CATEGORY', '["ADULT_TICKET", "CHILD_TICKET"]'::jsonb,
    '{"requiredCategories": ["ADULT_TICKET", "CHILD_TICKET"]}'::jsonb, 'ticket-family-package',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '90 day', 'system'
),
(
    'ACT_MALL_ORDER_200_30', 'MALL', 'ORDER_THRESHOLD', '乐园商城满200减30',
    '乐园商城商品满200元立减30元',
    80, 'MALL_ORDER', 'STACKABLE', 'AMOUNT', 20000, 3000, NULL,
    3000, 'ORDER', '{}'::jsonb,
    '{"minAmountCent": 20000}'::jsonb, 'mall-order-200-30',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '90 day', 'system'
),
(
    'ACT_MALL_FREE_FREIGHT', 'MALL', 'FREIGHT', '乐园商城满99包邮',
    '乐园商城商品满99元减免运费',
    70, 'FREIGHT', 'STACKABLE', 'FREE_FREIGHT', 9900, 0, NULL,
    NULL, 'FREIGHT', '{}'::jsonb,
    '{"minAmountCent": 9900}'::jsonb, 'mall-free-freight',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '90 day', 'system'
),
(
    'ACT_DINING_MAIN_5_OFF', 'DINING', 'ITEM_DISCOUNT', '主食每份立减5元',
    '园区餐饮主食类菜品每份立减5元',
    100, 'DINING_ITEM', 'STACKABLE', 'AMOUNT', 0, 500, NULL,
    NULL, 'CATEGORY', '["MAIN"]'::jsonb,
    '{"categoryId": "MAIN"}'::jsonb, 'dining-main-5-off',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '90 day', 'system'
),
(
    'ACT_DINING_AB_10_OFF', 'DINING', 'PACKAGE', '主食加饮品立减10元',
    '主食和饮品组合购买立减10元',
    90, 'DINING_PACKAGE', 'STACKABLE', 'AMOUNT', 0, 1000, NULL,
    1000, 'CATEGORY', '["MAIN", "DRINK"]'::jsonb,
    '{"requiredCategories": ["MAIN", "DRINK"]}'::jsonb, 'dining-ab-10-off',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '90 day', 'system'
),
(
    'ACT_DINING_ORDER_100_10', 'DINING', 'ORDER_THRESHOLD', '餐饮满100减10',
    '园区餐饮订单满100元立减10元',
    80, 'DINING_ORDER', 'STACKABLE', 'AMOUNT', 10000, 1000, NULL,
    1000, 'ORDER', '{}'::jsonb,
    '{"minAmountCent": 10000}'::jsonb, 'dining-order-100-10',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '90 day', 'system'
),
(
    'ACT_DINING_FREE_DELIVERY', 'DINING', 'FREIGHT', '餐饮配送费减免',
    '餐饮外卖配送费减免',
    70, 'FREIGHT', 'STACKABLE', 'FREE_FREIGHT', 0, 0, NULL,
    NULL, 'FREIGHT', '{}'::jsonb,
    '{"deliveryType": "DELIVERY"}'::jsonb, 'dining-free-delivery',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '90 day', 'system'
)
ON CONFLICT (activity_no) DO NOTHING;

INSERT INTO promotion_rule (
    rule_no, activity_no, scene_type, rule_name, rule_type, condition_payload,
    action_payload, drools_rule_key, salience, description
) VALUES
('RULE_TICKET_EARLY_BIRD', 'ACT_TICKET_EARLY_BIRD', 'TICKET', '门票早鸟规则', 'DROOLS', '{"daysBeforeVisitGte":3}'::jsonb, '{"discountPercent":90}'::jsonb, 'ticket-early-bird', 100, '提前购票命中早鸟价'),
('RULE_TICKET_FAMILY_PACKAGE', 'ACT_TICKET_FAMILY_PACKAGE', 'TICKET', '亲子套票规则', 'DROOLS', '{"requiredCategories":["ADULT_TICKET","CHILD_TICKET"]}'::jsonb, '{"discountAmountCent":3000}'::jsonb, 'ticket-family-package', 90, '成人票和儿童票组合命中'),
('RULE_MALL_ORDER_200_30', 'ACT_MALL_ORDER_200_30', 'MALL', '商城满减规则', 'DROOLS', '{"minAmountCent":20000}'::jsonb, '{"discountAmountCent":3000}'::jsonb, 'mall-order-200-30', 80, '商城满200减30'),
('RULE_MALL_FREE_FREIGHT', 'ACT_MALL_FREE_FREIGHT', 'MALL', '商城包邮规则', 'DROOLS', '{"minAmountCent":9900}'::jsonb, '{"freeFreight":true}'::jsonb, 'mall-free-freight', 70, '商城满99包邮'),
('RULE_DINING_MAIN_5_OFF', 'ACT_DINING_MAIN_5_OFF', 'DINING', '主食立减规则', 'DROOLS', '{"categoryId":"MAIN"}'::jsonb, '{"discountAmountCent":500}'::jsonb, 'dining-main-5-off', 100, '主食每份立减5元'),
('RULE_DINING_AB_10_OFF', 'ACT_DINING_AB_10_OFF', 'DINING', '餐饮组合规则', 'DROOLS', '{"requiredCategories":["MAIN","DRINK"]}'::jsonb, '{"discountAmountCent":1000}'::jsonb, 'dining-ab-10-off', 90, '主食加饮品立减10元'),
('RULE_DINING_ORDER_100_10', 'ACT_DINING_ORDER_100_10', 'DINING', '餐饮满减规则', 'DROOLS', '{"minAmountCent":10000}'::jsonb, '{"discountAmountCent":1000}'::jsonb, 'dining-order-100-10', 80, '餐饮满100减10'),
('RULE_DINING_FREE_DELIVERY', 'ACT_DINING_FREE_DELIVERY', 'DINING', '餐饮配送费减免规则', 'DROOLS', '{"deliveryType":"DELIVERY"}'::jsonb, '{"freeFreight":true}'::jsonb, 'dining-free-delivery', 70, '餐饮配送费减免')
ON CONFLICT (rule_no) DO NOTHING;

INSERT INTO promotion_coupon_template (
    template_no, template_name, scene_type, coupon_type, threshold_amount_cent,
    discount_amount_cent, target_scope, mutual_group_code, stack_mode,
    issue_start_at, issue_end_at, valid_start_at, valid_end_at,
    total_stock, issued_stock, used_stock, per_user_limit, description, created_by
) VALUES
('TPL_TICKET_BIRTHDAY_50', '门票生日券50元', 'TICKET', 'AMOUNT', 10000, 5000, 'ORDER', 'COUPON_TICKET', 'STACKABLE', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '90 day', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '30 day', 10000, 1, 0, 1, '会员生日月可用门票券', 'system'),
('TPL_MALL_PLATFORM_20', '商城平台券20元', 'MALL', 'AMOUNT', 10000, 2000, 'ORDER', 'COUPON_PLATFORM', 'STACKABLE', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '90 day', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '30 day', 10000, 1, 0, 1, '乐园商城平台通用券', 'system'),
('TPL_DINING_10', '餐饮券10元', 'DINING', 'AMOUNT', 5000, 1000, 'ORDER', 'COUPON_DINING', 'STACKABLE', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '90 day', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '30 day', 10000, 1, 0, 1, '园区餐饮通用券', 'system')
ON CONFLICT (template_no) DO NOTHING;

INSERT INTO promotion_member_coupon (
    coupon_no, template_no, user_id, scene_type, coupon_status, issued_at, expired_at
) VALUES
('CP_TICKET_BIRTHDAY_50', 'TPL_TICKET_BIRTHDAY_50', 'USER10001', 'TICKET', 'AVAILABLE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '30 day'),
('CP_MALL_PLATFORM_20', 'TPL_MALL_PLATFORM_20', 'USER10001', 'MALL', 'AVAILABLE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '30 day'),
('CP_DINING_10', 'TPL_DINING_10', 'USER10001', 'DINING', 'AVAILABLE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '30 day')
ON CONFLICT (coupon_no) DO NOTHING;
