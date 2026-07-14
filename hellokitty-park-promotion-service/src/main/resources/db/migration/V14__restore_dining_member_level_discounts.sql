INSERT INTO promotion_activity (
    activity_no, scene_type, activity_type, activity_name, description, priority, mutual_group_code,
    stack_mode, discount_method, threshold_amount_cent, discount_amount_cent, discount_percent,
    max_discount_cent, target_scope, target_ids, rule_expression, rule_script_key,
    start_at, end_at, created_by, updated_by
) VALUES
(
    'ACT_DINING_MEMBER_L1_95', 'DINING', 'MEMBER_DISCOUNT', '初级会员餐饮9.5折',
    '园内餐厅及小食店铺消费享9.5折',
    75, 'DINING_MEMBER', 'STACKABLE', 'PERCENT', 0, 0, 95.00,
    NULL, 'ORDER', '{}'::jsonb,
    '{"memberLevels":["L1"],"discountPercent":95}'::jsonb, 'dining-member-l1-95',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '10 years', 'system', 'system'
),
(
    'ACT_DINING_MEMBER_L2_85', 'DINING', 'MEMBER_DISCOUNT', '中级会员餐饮8.5折',
    '园内餐厅及小食店铺消费享8.5折',
    75, 'DINING_MEMBER', 'STACKABLE', 'PERCENT', 0, 0, 85.00,
    NULL, 'ORDER', '{}'::jsonb,
    '{"memberLevels":["L2"],"discountPercent":85}'::jsonb, 'dining-member-l2-85',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '10 years', 'system', 'system'
),
(
    'ACT_DINING_MEMBER_L3_80', 'DINING', 'MEMBER_DISCOUNT', '高级会员餐饮8折',
    '园内餐厅及小食店铺消费享8折',
    75, 'DINING_MEMBER', 'STACKABLE', 'PERCENT', 0, 0, 80.00,
    NULL, 'ORDER', '{}'::jsonb,
    '{"memberLevels":["L3"],"discountPercent":80}'::jsonb, 'dining-member-l3-80',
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
('RULE_DINING_MEMBER_L1_95', 'ACT_DINING_MEMBER_L1_95', 'DINING', '餐饮初级会员折扣规则', 'DROOLS', '{"memberLevels":["L1"]}'::jsonb, '{"discountPercent":95}'::jsonb, 'dining-member-l1-95', 75, '餐饮初级会员9.5折'),
('RULE_DINING_MEMBER_L2_85', 'ACT_DINING_MEMBER_L2_85', 'DINING', '餐饮中级会员折扣规则', 'DROOLS', '{"memberLevels":["L2"]}'::jsonb, '{"discountPercent":85}'::jsonb, 'dining-member-l2-85', 75, '餐饮中级会员8.5折'),
('RULE_DINING_MEMBER_L3_80', 'ACT_DINING_MEMBER_L3_80', 'DINING', '餐饮高级会员折扣规则', 'DROOLS', '{"memberLevels":["L3"]}'::jsonb, '{"discountPercent":80}'::jsonb, 'dining-member-l3-80', 75, '餐饮高级会员8折')
ON CONFLICT (rule_no) DO UPDATE
SET activity_no = EXCLUDED.activity_no,
    scene_type = EXCLUDED.scene_type,
    rule_name = EXCLUDED.rule_name,
    rule_type = EXCLUDED.rule_type,
    condition_payload = EXCLUDED.condition_payload,
    action_payload = EXCLUDED.action_payload,
    drools_rule_key = EXCLUDED.drools_rule_key,
    salience = EXCLUDED.salience,
    description = EXCLUDED.description,
    status = 'ENABLED',
    updated_at = CURRENT_TIMESTAMP,
    version = promotion_rule.version + 1;
