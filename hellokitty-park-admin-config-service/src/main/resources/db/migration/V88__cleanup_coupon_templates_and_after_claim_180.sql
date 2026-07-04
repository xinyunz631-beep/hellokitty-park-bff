WITH target_templates(template_no) AS (
    VALUES ('5260520050000042'), ('5260627050000300')
)
UPDATE admin_marketing_coupon_template
   SET deleted = TRUE,
       publish_status = 'offline',
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE deleted = FALSE
   AND (
       (payload ->> 'couponTemplateId') IN (SELECT template_no FROM target_templates)
       OR (payload ->> 'couponCode') IN (SELECT template_no FROM target_templates)
       OR record_id IN (SELECT template_no FROM target_templates)
       OR title = 'UAT测试-20260627-优惠券模板-001'
   );

WITH target_templates(template_no) AS (
    VALUES ('5260520050000042'), ('5260627050000300')
)
UPDATE promotion_coupon_template
   SET deleted = TRUE,
       status = 'DISABLED',
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE deleted = FALSE
   AND template_no IN (SELECT template_no FROM target_templates);

WITH target_templates(template_no) AS (
    VALUES ('5260520050000042'), ('5260627050000300')
)
UPDATE admin_marketing_coupon_template
   SET payload = (
           (COALESCE(payload, '{}'::jsonb) - 'validStartAt' - 'validEndAt' - 'expiredAt' - 'validityText')
           || jsonb_build_object('validityType', 'afterClaim', 'validDaysAfterClaim', 180)
       ),
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE deleted = FALSE
   AND COALESCE(payload ->> 'couponTemplateId', record_id) NOT IN (SELECT template_no FROM target_templates)
   AND title <> 'UAT测试-20260627-优惠券模板-001'
   AND (
       (payload ->> 'validityType') IS DISTINCT FROM 'afterClaim'
       OR (payload ->> 'validDaysAfterClaim') IS DISTINCT FROM '180'
   );

WITH target_templates(template_no) AS (
    VALUES ('5260520050000042'), ('5260627050000300')
)
UPDATE promotion_coupon_template
   SET validity_type = 'AFTER_CLAIM',
       valid_days_after_claim = 180,
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE deleted = FALSE
   AND template_no NOT IN (SELECT template_no FROM target_templates)
   AND (
       validity_type IS DISTINCT FROM 'AFTER_CLAIM'
       OR valid_days_after_claim IS DISTINCT FROM 180
   );
