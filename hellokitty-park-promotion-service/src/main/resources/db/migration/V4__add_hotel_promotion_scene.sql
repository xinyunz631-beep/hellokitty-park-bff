ALTER TABLE promotion_holiday_calendar
    DROP CONSTRAINT IF EXISTS ck_promotion_holiday_scene;

ALTER TABLE promotion_holiday_calendar
    ADD CONSTRAINT ck_promotion_holiday_scene
        CHECK (scene_type IN ('ALL', 'TICKET', 'MALL', 'DINING', 'HOTEL'));

COMMENT ON COLUMN promotion_holiday_calendar.scene_type IS '适用场景：ALL 全场景，TICKET 门票，MALL 乐园商城，DINING 园区餐饮，HOTEL 酒店预订';

INSERT INTO promotion_activity (
    activity_no, scene_type, activity_type, activity_name, description,
    priority, mutual_group_code, stack_mode, discount_method, threshold_amount_cent,
    discount_amount_cent, discount_percent, max_discount_cent, target_scope, target_ids,
    rule_expression, rule_script_key, start_at, end_at, holiday_available, status, created_by
) VALUES (
    'ACT_HOTEL_ORDER_500_50', 'HOTEL', 'ORDER_THRESHOLD', '酒店满500减50',
    '酒店预订订单满500元立减50元',
    80, 'HOTEL_ORDER', 'STACKABLE', 'AMOUNT', 50000,
    5000, NULL, 5000, 'ORDER', '{}'::jsonb,
    '{"minAmountCent":50000,"discountAmountCent":5000}'::jsonb, 'hotel-order-500-50',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day',
    TRUE, 'ENABLED', 'system'
) ON CONFLICT (activity_no) DO NOTHING;

INSERT INTO promotion_rule (
    rule_no, activity_no, scene_type, rule_name, rule_type, condition_payload,
    action_payload, drools_rule_key, salience, description
) VALUES (
    'RULE_HOTEL_ORDER_500_50', 'ACT_HOTEL_ORDER_500_50', 'HOTEL', '酒店满减规则',
    'DROOLS', '{"minAmountCent":50000}'::jsonb, '{"discountAmountCent":5000}'::jsonb,
    'hotel-order-500-50', 80, '酒店满500减50'
) ON CONFLICT (rule_no) DO NOTHING;

INSERT INTO promotion_coupon_template (
    template_no, template_name, scene_type, coupon_type, threshold_amount_cent,
    discount_amount_cent, target_scope, mutual_group_code, stack_mode,
    issue_start_at, issue_end_at, valid_start_at, valid_end_at, total_stock,
    issued_stock, used_stock, per_user_limit, holiday_available, description, created_by
) VALUES (
    'TPL_HOTEL_50', '酒店预订券50元', 'HOTEL', 'AMOUNT', 50000,
    5000, 'ORDER', 'COUPON_HOTEL', 'STACKABLE',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '90 day',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '180 day',
    10000, 0, 0, 1, TRUE, '酒店预订通用券', 'system'
) ON CONFLICT (template_no) DO NOTHING;

INSERT INTO promotion_member_coupon (
    coupon_no, template_no, user_id, scene_type, coupon_status, issued_at, expired_at
) VALUES (
    'CP_HOTEL_50', 'TPL_HOTEL_50', 'USER10001', 'HOTEL', 'AVAILABLE',
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '90 day'
) ON CONFLICT (coupon_no) DO NOTHING;
