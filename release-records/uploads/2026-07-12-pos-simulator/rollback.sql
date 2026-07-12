BEGIN;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
          FROM promotion_member_coupon
         WHERE coupon_no IN ('6260704000002104', '6260712050000001')
           AND coupon_status IN ('LOCKED', 'USED')
    ) THEN
        RAISE EXCEPTION 'POS test coupon is locked or used; refund it before rollback';
    END IF;
END
$$;

UPDATE promotion_activity
   SET activity_name = '初级会员餐饮9.5折',
       description = '园内餐厅及小食店铺消费享9.5折',
       discount_percent = 95.00,
       rule_expression = jsonb_set(
           COALESCE(rule_expression, '{}'::jsonb),
           '{discountPercent}',
           '95'::jsonb,
           TRUE
       ),
       rule_script_key = 'dining-member-l1-95',
       updated_by = 'business-ops-rollback',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE activity_no = 'ACT_DINING_MEMBER_L1_95'
   AND deleted = FALSE;

UPDATE crm_member_coupon_instance
   SET template_no = '5260625050000296',
       scene_type = 'ALL',
       extra_payload = jsonb_set(
           jsonb_set(
               jsonb_set(
                   jsonb_set(extra_payload, '{couponTemplateId}', to_jsonb('5260625050000296'::text), TRUE),
                   '{exchangeCouponTemplateId}', to_jsonb('5260625050000296'::text), TRUE
               ),
               '{sceneType}', to_jsonb('ALL'::text), TRUE
           ),
           '{businessType}', to_jsonb('ALL'::text), TRUE
       ),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE coupon_instance_no = '6260704000002104'
   AND member_no = '1260701000000261'
   AND coupon_status = 'AVAILABLE'
   AND deleted = FALSE;

UPDATE promotion_member_coupon
   SET template_no = '5260625050000296',
       scene_type = 'ALL',
       source = 'kcoin',
       source_name = 'K 币兑换',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE coupon_no = '6260704000002104'
   AND coupon_status = 'AVAILABLE';

UPDATE crm_entry_config_item
   SET extra_payload = jsonb_set(
           jsonb_set(
               jsonb_set(
                   jsonb_set(extra_payload::jsonb, '{couponTemplateId}', to_jsonb('KCOIN_GIFT_VOUCHER_20260625'::text), TRUE),
                   '{exchangeCouponTemplateId}', to_jsonb('KCOIN_GIFT_VOUCHER_20260625'::text), TRUE
               ),
               '{sceneType}', to_jsonb('ALL'::text), TRUE
           ),
           '{businessType}', to_jsonb('ALL'::text), TRUE
       )::text,
       updated_by = 'business-ops-rollback',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE item_no = '10201036917'
   AND item_type = 'EXCHANGE'
   AND deleted = FALSE;

WITH voided_coupon AS (
UPDATE crm_member_coupon_instance
   SET coupon_status = 'VOIDED',
       voided_at = CURRENT_TIMESTAMP,
       deleted = TRUE,
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE coupon_instance_no = '6260712050000001'
   AND member_no = '1260701000000261'
   AND coupon_status = 'AVAILABLE'
   AND deleted = FALSE
 RETURNING member_no
)
UPDATE crm_member_stat
   SET coupon_count = GREATEST(coupon_count - 1, 0)
 WHERE member_no = '1260701000000261'
   AND EXISTS (SELECT 1 FROM voided_coupon);

UPDATE promotion_member_coupon
   SET coupon_status = 'EXPIRED',
       expired_at = CURRENT_TIMESTAMP,
       source_name = 'POS餐饮5元测试-已回滚',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE coupon_no = '6260712050000001'
   AND coupon_status = 'AVAILABLE';

UPDATE promotion_coupon_template
   SET status = 'DISABLED',
       deleted = TRUE,
       updated_by = 'business-ops-rollback',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE template_no IN ('5260712050000001', '5260712050000002', 'KCOIN_EXCHANGE_10201036917');

COMMIT;
