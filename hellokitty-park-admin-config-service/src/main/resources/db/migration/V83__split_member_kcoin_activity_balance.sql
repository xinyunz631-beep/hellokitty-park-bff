ALTER TABLE crm_member_profile
    ADD COLUMN IF NOT EXISTS card_coin_balance_cent BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS activity_balance_cent BIGINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN crm_member_profile.card_coin_balance_cent IS 'K 币/卡币可用余额，单位分，来源为老系统卡币账户';
COMMENT ON COLUMN crm_member_profile.activity_balance_cent IS '活动币可用余额，单位分，来源为老系统活动币账户';
COMMENT ON COLUMN crm_member_profile.gift_balance_cent IS '兼容活动币可用余额，单位分';
COMMENT ON COLUMN crm_member_profile.card_balance_cent IS '会员账户资产总额，单位分，不作为 K 币单项余额读取';
