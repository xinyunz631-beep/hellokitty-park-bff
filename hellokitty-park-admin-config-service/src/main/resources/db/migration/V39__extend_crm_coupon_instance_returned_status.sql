DO $$
BEGIN
    IF EXISTS (
        SELECT 1
          FROM pg_constraint
         WHERE conname = 'ck_crm_member_coupon_instance_status'
           AND conrelid = 'public.crm_member_coupon_instance'::regclass
    ) THEN
        ALTER TABLE public.crm_member_coupon_instance
            DROP CONSTRAINT ck_crm_member_coupon_instance_status;
    END IF;
END $$;

ALTER TABLE public.crm_member_coupon_instance
    ADD CONSTRAINT ck_crm_member_coupon_instance_status CHECK (
        coupon_status IN ('AVAILABLE', 'LOCKED', 'USED', 'EXPIRED', 'VOIDED', 'RETURNED')
    );

COMMENT ON CONSTRAINT ck_crm_member_coupon_instance_status
    ON public.crm_member_coupon_instance
    IS 'CRM 会员券实例状态：AVAILABLE/LOCKED/USED/EXPIRED/VOIDED/RETURNED';
