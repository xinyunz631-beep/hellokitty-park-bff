UPDATE crm_member_coupon_instance c
   SET coupon_status = 'USED',
       locked_at = p.locked_at,
       used_at = p.used_at,
       lock_order_no = p.lock_order_no,
       used_order_no = p.used_order_no,
       updated_at = CURRENT_TIMESTAMP,
       version = c.version + 1
  FROM promotion_member_coupon p
 WHERE c.coupon_instance_no = p.coupon_no
   AND c.deleted = FALSE
   AND p.coupon_status = 'USED'
   AND (
       c.coupon_status IS DISTINCT FROM 'USED'
       OR c.locked_at IS DISTINCT FROM p.locked_at
       OR c.used_at IS DISTINCT FROM p.used_at
       OR c.lock_order_no IS DISTINCT FROM p.lock_order_no
       OR c.used_order_no IS DISTINCT FROM p.used_order_no
   );
