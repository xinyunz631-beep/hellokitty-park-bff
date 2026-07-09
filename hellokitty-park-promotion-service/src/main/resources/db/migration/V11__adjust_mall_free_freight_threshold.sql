UPDATE promotion_activity
SET activity_name = '乐园商城满200包邮',
    description = '乐园商城商品满200元减免运费',
    threshold_amount_cent = 20000,
    rule_expression = jsonb_set(
            COALESCE(rule_expression, '{}'::jsonb),
            '{minAmountCent}',
            '20000'::jsonb,
            TRUE
    ),
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE activity_no = 'ACT_MALL_FREE_FREIGHT';

UPDATE promotion_rule
SET condition_payload = jsonb_set(
            COALESCE(condition_payload, '{}'::jsonb),
            '{minAmountCent}',
            '20000'::jsonb,
            TRUE
    ),
    description = '商城满200包邮',
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE activity_no = 'ACT_MALL_FREE_FREIGHT';
