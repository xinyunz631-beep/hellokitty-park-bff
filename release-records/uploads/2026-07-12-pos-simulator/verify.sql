SELECT member_no,
       level_code,
       card_coin_balance_cent,
       activity_balance_cent
  FROM crm_member_profile
 WHERE member_no = '1260701000000261';

SELECT activity_no,
       activity_name,
       discount_percent,
       rule_expression,
       updated_at
  FROM promotion_activity
 WHERE activity_no = 'ACT_DINING_MEMBER_L1_95';

SELECT coupon.coupon_no,
       coupon.template_no,
       coupon.scene_type,
       coupon.coupon_status,
       coupon.refund_return_status,
       template.template_name,
       template.target_scope,
       template.target_ids,
       template.discount_amount_cent
  FROM promotion_member_coupon coupon
  JOIN promotion_coupon_template template
    ON template.template_no = coupon.template_no
 WHERE coupon.coupon_no IN (
       '6260704000001973',
       '6260704000002104',
       '6260712050000001'
 )
 ORDER BY coupon.coupon_no;

SELECT item_no,
       extra_payload::jsonb ->> 'couponTemplateId' AS coupon_template_id,
       extra_payload::jsonb ->> 'exchangeCouponTemplateId' AS exchange_coupon_template_id,
       extra_payload::jsonb ->> 'sceneType' AS scene_type,
       extra_payload::jsonb ->> 'businessType' AS business_type
  FROM crm_entry_config_item
 WHERE item_no = '10201036917';

SELECT vendor,
       operation,
       call_status,
       business_order_no,
       vendor_code,
       duration_ms,
       created_at
  FROM thirdparty_api_call_log
 WHERE business_order_no = 'HKPPOSDIN260712122000001'
 ORDER BY created_at;

SELECT COUNT(*) AS active_non_numeric_template_count
  FROM promotion_coupon_template
 WHERE deleted = FALSE
   AND template_no !~ '^[0-9]{12,16}$';
