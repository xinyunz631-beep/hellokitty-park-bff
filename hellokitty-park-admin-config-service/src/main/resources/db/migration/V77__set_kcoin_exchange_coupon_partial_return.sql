UPDATE promotion_coupon_template
   SET refund_return_policy = 'PARTIAL_RETURN',
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE template_no IN (
           'KCOIN_EXCHANGE_10201036917',
           'KCOIN_EXCHANGE_10201036918',
           'KCOIN_EXCHANGE_10201036921',
           'KCOIN_EXCHANGE_10201036922',
           'KCOIN_EXCHANGE_10301040080',
           'KCOIN_EXCHANGE_10302040114'
       )
   AND COALESCE(refund_return_policy, '') <> 'PARTIAL_RETURN';
