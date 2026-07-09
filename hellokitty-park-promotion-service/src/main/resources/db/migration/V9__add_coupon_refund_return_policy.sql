ALTER TABLE promotion_coupon_template
    ADD COLUMN IF NOT EXISTS refund_return_policy VARCHAR(32);

COMMENT ON COLUMN promotion_coupon_template.refund_return_policy IS '退款返还口径：RETURN_ON_FULL_REFUND 整单退款返还，NO_RETURN_AFTER_REDEEM 核销后不返还，MANUAL_REVIEW 人工审核返还，PARTIAL_RETURN 按指定券或部分退款返还';

UPDATE promotion_coupon_template pct
   SET refund_return_policy = CASE amt.payload ->> 'refundReturnPolicy'
       WHEN 'returnOnFullRefund' THEN 'RETURN_ON_FULL_REFUND'
       WHEN 'noReturnAfterRedeem' THEN 'NO_RETURN_AFTER_REDEEM'
       WHEN 'manualReview' THEN 'MANUAL_REVIEW'
       WHEN 'partialReturn' THEN 'PARTIAL_RETURN'
       ELSE pct.refund_return_policy
   END
  FROM admin_marketing_coupon_template amt
 WHERE amt.record_id = pct.template_no
   AND amt.deleted = FALSE
   AND COALESCE(NULLIF(amt.payload ->> 'refundReturnPolicy', ''), '') <> '';

UPDATE promotion_coupon_template
   SET refund_return_policy = 'RETURN_ON_FULL_REFUND'
 WHERE refund_return_policy IS NULL;

ALTER TABLE promotion_coupon_template
    ALTER COLUMN refund_return_policy SET DEFAULT 'RETURN_ON_FULL_REFUND';

ALTER TABLE promotion_coupon_template
    ALTER COLUMN refund_return_policy SET NOT NULL;

ALTER TABLE promotion_refund_return_operation
    ADD COLUMN IF NOT EXISTS pending_review_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS pending_review_coupon_nos TEXT NOT NULL DEFAULT '[]',
    ADD COLUMN IF NOT EXISTS not_returned_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS not_returned_coupon_nos TEXT NOT NULL DEFAULT '[]';

COMMENT ON COLUMN promotion_refund_return_operation.pending_review_count IS '首次操作进入人工审核返还的券数量';
COMMENT ON COLUMN promotion_refund_return_operation.pending_review_coupon_nos IS '首次操作进入人工审核返还的券号 JSON 数组';
COMMENT ON COLUMN promotion_refund_return_operation.not_returned_count IS '首次操作明确不返还的券数量';
COMMENT ON COLUMN promotion_refund_return_operation.not_returned_coupon_nos IS '首次操作明确不返还的券号 JSON 数组';
