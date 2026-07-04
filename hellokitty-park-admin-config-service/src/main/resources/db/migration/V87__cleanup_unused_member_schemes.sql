UPDATE admin_member_scheme
   SET scheme_status = 'disabled',
       deleted = TRUE,
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE deleted = FALSE
   AND (
       scheme_id IN ('member_annual_scheme', 'member_family_scheme')
       OR scheme_name IN ('年卡会员成长方案', '亲子家庭会员方案')
   );

UPDATE admin_member_scheme
   SET growth_policy = COALESCE(growth_policy, '{}'::jsonb)
           || jsonb_build_object(
               'description', '成长值按票务、酒店、商城消费和入园行为累计。'
           ),
       points_policy = COALESCE(points_policy, '{}'::jsonb)
           || jsonb_build_object(
               'description', '积分按实付金额累计，退单后回退。'
           ),
       downgrade_policy = COALESCE(NULLIF(downgrade_policy, ''), 'retain'),
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE deleted = FALSE
   AND scheme_id = 'member_default_scheme';

UPDATE admin_marketing_coupon_template
   SET payload = jsonb_set(
           COALESCE(payload, '{}'::jsonb),
           '{displayTab}',
           to_jsonb('memberOnly'::text),
           TRUE
       ),
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE deleted = FALSE
   AND COALESCE(NULLIF(payload ->> 'displayTab', ''), 'recommend') = 'recommend';

UPDATE admin_marketing_claim_activity
   SET payload = jsonb_set(
           COALESCE(payload, '{}'::jsonb),
           '{displayTab}',
           to_jsonb('memberOnly'::text),
           TRUE
       ),
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE deleted = FALSE
   AND COALESCE(NULLIF(payload ->> 'displayTab', ''), 'recommend') = 'recommend';
