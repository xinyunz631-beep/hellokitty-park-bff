ALTER TABLE crm_member_profile
    ADD COLUMN IF NOT EXISTS phone_country_code VARCHAR(8) NOT NULL DEFAULT '86',
    ADD COLUMN IF NOT EXISTS member_scheme_id VARCHAR(64),
    ADD COLUMN IF NOT EXISTS member_scheme_name VARCHAR(128),
    ADD COLUMN IF NOT EXISTS primary_card_no VARCHAR(96);

COMMENT ON COLUMN crm_member_profile.phone_country_code IS '会员手机号国家区号，线下补录默认 86';
COMMENT ON COLUMN crm_member_profile.member_scheme_id IS '会员方案 ID，支撑后台补录开卡和会员 360 展示';
COMMENT ON COLUMN crm_member_profile.member_scheme_name IS '会员方案名称快照';
COMMENT ON COLUMN crm_member_profile.primary_card_no IS '线下补录或开卡时登记的主会员卡号';

CREATE INDEX IF NOT EXISTS idx_crm_member_profile_primary_card_no
    ON crm_member_profile (primary_card_no)
    WHERE primary_card_no IS NOT NULL AND primary_card_no <> '' AND deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_crm_member_profile_phone_lookup
    ON crm_member_profile (phone_country_code, phone)
    WHERE phone IS NOT NULL AND phone <> '' AND deleted = FALSE;

ALTER TABLE crm_member_coupon_instance
    DROP CONSTRAINT IF EXISTS ck_crm_member_coupon_instance_status;

ALTER TABLE crm_member_coupon_instance
    ADD CONSTRAINT ck_crm_member_coupon_instance_status CHECK (
        coupon_status IN ('AVAILABLE', 'LOCKED', 'FROZEN', 'USED', 'EXPIRED', 'VOIDED', 'RETURNED')
    );

COMMENT ON COLUMN crm_member_coupon_instance.coupon_status
    IS 'CRM 会员券实例状态：AVAILABLE/LOCKED/FROZEN/USED/EXPIRED/VOIDED/RETURNED';
