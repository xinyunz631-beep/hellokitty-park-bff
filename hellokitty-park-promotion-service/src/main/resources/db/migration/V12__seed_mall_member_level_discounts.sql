INSERT INTO promotion_activity (
    activity_no, scene_type, activity_type, activity_name, description, priority, mutual_group_code,
    stack_mode, discount_method, threshold_amount_cent, discount_amount_cent, discount_percent,
    max_discount_cent, target_scope, target_ids, rule_expression, rule_script_key,
    start_at, end_at, created_by, updated_by
) VALUES
(
    'ACT_MALL_MEMBER_L1_98', 'MALL', 'MEMBER_DISCOUNT', '初级会员购物9.8折',
    '初级会员线上官方商城消费享9.8折',
    75, 'MALL_MEMBER', 'STACKABLE', 'PERCENT', 0, 0, 98.00,
    NULL, 'ORDER', '{}'::jsonb,
    '{"memberLevels":["L1"],"discountPercent":98}'::jsonb, 'mall-member-l1-98',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '10 years', 'system', 'system'
),
(
    'ACT_MALL_MEMBER_L2_92', 'MALL', 'MEMBER_DISCOUNT', '中级会员购物9.2折',
    '中级会员线上官方商城消费享9.2折',
    75, 'MALL_MEMBER', 'STACKABLE', 'PERCENT', 0, 0, 92.00,
    NULL, 'ORDER', '{}'::jsonb,
    '{"memberLevels":["L2"],"discountPercent":92}'::jsonb, 'mall-member-l2-92',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '10 years', 'system', 'system'
),
(
    'ACT_MALL_MEMBER_L3_88', 'MALL', 'MEMBER_DISCOUNT', '高级会员购物8.8折',
    '高级会员线上官方商城消费享8.8折',
    75, 'MALL_MEMBER', 'STACKABLE', 'PERCENT', 0, 0, 88.00,
    NULL, 'ORDER', '{}'::jsonb,
    '{"memberLevels":["L3"],"discountPercent":88}'::jsonb, 'mall-member-l3-88',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '10 years', 'system', 'system'
)
ON CONFLICT (activity_no) DO UPDATE
SET activity_name = EXCLUDED.activity_name,
    description = EXCLUDED.description,
    status = 'ENABLED',
    priority = EXCLUDED.priority,
    mutual_group_code = EXCLUDED.mutual_group_code,
    stack_mode = EXCLUDED.stack_mode,
    discount_method = EXCLUDED.discount_method,
    threshold_amount_cent = EXCLUDED.threshold_amount_cent,
    discount_amount_cent = EXCLUDED.discount_amount_cent,
    discount_percent = EXCLUDED.discount_percent,
    max_discount_cent = EXCLUDED.max_discount_cent,
    target_scope = EXCLUDED.target_scope,
    target_ids = EXCLUDED.target_ids,
    rule_expression = EXCLUDED.rule_expression,
    rule_script_key = EXCLUDED.rule_script_key,
    start_at = EXCLUDED.start_at,
    end_at = EXCLUDED.end_at,
    updated_by = 'system',
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = promotion_activity.version + 1;

INSERT INTO promotion_rule (
    rule_no, activity_no, scene_type, rule_name, rule_type, condition_payload,
    action_payload, drools_rule_key, salience, description
) VALUES
('RULE_MALL_MEMBER_L1_98', 'ACT_MALL_MEMBER_L1_98', 'MALL', '商城初级会员折扣规则', 'DROOLS', '{"memberLevels":["L1"]}'::jsonb, '{"discountPercent":98}'::jsonb, 'mall-member-l1-98', 75, '商城初级会员9.8折'),
('RULE_MALL_MEMBER_L2_92', 'ACT_MALL_MEMBER_L2_92', 'MALL', '商城中级会员折扣规则', 'DROOLS', '{"memberLevels":["L2"]}'::jsonb, '{"discountPercent":92}'::jsonb, 'mall-member-l2-92', 75, '商城中级会员9.2折'),
('RULE_MALL_MEMBER_L3_88', 'ACT_MALL_MEMBER_L3_88', 'MALL', '商城高级会员折扣规则', 'DROOLS', '{"memberLevels":["L3"]}'::jsonb, '{"discountPercent":88}'::jsonb, 'mall-member-l3-88', 75, '商城高级会员8.8折')
ON CONFLICT (rule_no) DO UPDATE
SET condition_payload = EXCLUDED.condition_payload,
    action_payload = EXCLUDED.action_payload,
    drools_rule_key = EXCLUDED.drools_rule_key,
    salience = EXCLUDED.salience,
    description = EXCLUDED.description,
    status = 'ENABLED',
    updated_at = CURRENT_TIMESTAMP,
    version = promotion_rule.version + 1;
