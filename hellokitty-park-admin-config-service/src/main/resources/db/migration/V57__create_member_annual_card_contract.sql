ALTER TABLE admin_ticket_product
    ADD COLUMN IF NOT EXISTS fulfillment_type VARCHAR(64),
    ADD COLUMN IF NOT EXISTS real_name_required BOOLEAN,
    ADD COLUMN IF NOT EXISTS required_fields JSONB,
    ADD COLUMN IF NOT EXISTS traveler_slot_mode VARCHAR(64),
    ADD COLUMN IF NOT EXISTS verification_methods JSONB,
    ADD COLUMN IF NOT EXISTS entry_methods JSONB,
    ADD COLUMN IF NOT EXISTS usage_instruction_html TEXT,
    ADD COLUMN IF NOT EXISTS card_rule JSONB;

UPDATE admin_ticket_product
   SET fulfillment_type = COALESCE(
           fulfillment_type,
           CASE
               WHEN product_type = 'annualPass' THEN 'ANNUAL_CARD_ASSET'
               WHEN product_type = 'fastPass' OR category_section = 'fastPass' THEN 'LOCAL_FAST_PASS_VOUCHER'
               ELSE 'TICKET_VOUCHER'
           END
       ),
       real_name_required = COALESCE(
           real_name_required,
           CASE WHEN product_type = 'fastPass' OR category_section = 'fastPass' THEN FALSE ELSE TRUE END
       ),
       required_fields = COALESCE(
           required_fields,
           CASE
               WHEN product_type = 'annualPass' THEN '["holderName","holderIdCard","holderPhone"]'::jsonb
               WHEN product_type = 'fastPass' OR category_section = 'fastPass' THEN '[]'::jsonb
               ELSE '["travelerName","travelerIdCard","travelerPhone"]'::jsonb
           END
       ),
       traveler_slot_mode = COALESCE(
           traveler_slot_mode,
           CASE
               WHEN product_type = 'annualPass' THEN 'annualAdultHolder'
               WHEN product_type = 'fastPass' OR category_section = 'fastPass' THEN 'noRealName'
               ELSE 'singleTraveler'
           END
       ),
       verification_methods = COALESCE(
           verification_methods,
           CASE
               WHEN product_type = 'annualPass' THEN '["ID_CARD","PHYSICAL_CARD"]'::jsonb
               WHEN product_type = 'fastPass' OR category_section = 'fastPass' THEN '["QR_CODE"]'::jsonb
               ELSE '["ID_CARD","QR_CODE"]'::jsonb
           END
       ),
       entry_methods = COALESCE(
           entry_methods,
           CASE
               WHEN product_type = 'annualPass' THEN '["ID_CARD","PHYSICAL_CARD"]'::jsonb
               WHEN product_type = 'fastPass' OR category_section = 'fastPass' THEN '["QR_CODE"]'::jsonb
               ELSE '["ID_CARD","QR_CODE"]'::jsonb
           END
       ),
       usage_instruction_html = COALESCE(usage_instruction_html, notice),
       card_rule = COALESCE(
           card_rule,
           CASE
               WHEN product_type = 'annualPass' THEN
                   jsonb_build_object(
                       'activationRequired', TRUE,
                       'activationMode', 'OFFLINE_FACE_ACTIVATION',
                       'validityStartMode', 'ACTIVATED_AT',
                       'validMonths', 12,
                       'entryMethods', '["ID_CARD","PHYSICAL_CARD"]'::jsonb,
                       'physicalCardSupported', TRUE,
                       'faceActivationRequired', TRUE
                   )
               ELSE '{}'::jsonb
           END
       );

ALTER TABLE admin_ticket_product
    ALTER COLUMN fulfillment_type SET DEFAULT 'TICKET_VOUCHER',
    ALTER COLUMN real_name_required SET DEFAULT TRUE,
    ALTER COLUMN required_fields SET DEFAULT '["travelerName","travelerIdCard","travelerPhone"]'::jsonb,
    ALTER COLUMN traveler_slot_mode SET DEFAULT 'singleTraveler',
    ALTER COLUMN verification_methods SET DEFAULT '["ID_CARD","QR_CODE"]'::jsonb,
    ALTER COLUMN entry_methods SET DEFAULT '["ID_CARD","QR_CODE"]'::jsonb,
    ALTER COLUMN card_rule SET DEFAULT '{}'::jsonb;

ALTER TABLE admin_ticket_product
    ALTER COLUMN fulfillment_type SET NOT NULL,
    ALTER COLUMN real_name_required SET NOT NULL,
    ALTER COLUMN required_fields SET NOT NULL,
    ALTER COLUMN traveler_slot_mode SET NOT NULL,
    ALTER COLUMN verification_methods SET NOT NULL,
    ALTER COLUMN entry_methods SET NOT NULL,
    ALTER COLUMN card_rule SET NOT NULL;

ALTER TABLE admin_ticket_product
    DROP CONSTRAINT IF EXISTS ck_admin_ticket_product_fulfillment_type;

ALTER TABLE admin_ticket_product
    ADD CONSTRAINT ck_admin_ticket_product_fulfillment_type
        CHECK (fulfillment_type IN ('TICKET_VOUCHER', 'LOCAL_FAST_PASS_VOUCHER', 'ANNUAL_CARD_ASSET'));

CREATE TABLE IF NOT EXISTS member_annual_card (
    id BIGSERIAL PRIMARY KEY,
    card_id VARCHAR(64) NOT NULL UNIQUE,
    card_no VARCHAR(64) NOT NULL UNIQUE,
    member_no VARCHAR(64),
    user_id VARCHAR(128),
    external_user_id VARCHAR(128),
    product_code VARCHAR(96) NOT NULL,
    product_name VARCHAR(128) NOT NULL,
    sku_id VARCHAR(128),
    sku_name VARCHAR(128),
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_ACTIVATION',
    holder_name VARCHAR(128),
    holder_mobile VARCHAR(64),
    holder_id_card VARCHAR(64),
    holder_id_card_masked VARCHAR(64),
    order_no VARCHAR(64) NOT NULL,
    order_item_no VARCHAR(64),
    valid_from TIMESTAMPTZ,
    valid_to TIMESTAMPTZ,
    activated_at TIMESTAMPTZ,
    activated_by VARCHAR(64),
    activation_store_id VARCHAR(64),
    activation_store_name VARCHAR(128),
    physical_card_no VARCHAR(64),
    entry_methods JSONB NOT NULL DEFAULT '["ID_CARD","PHYSICAL_CARD"]'::jsonb,
    usage_instruction_html TEXT,
    card_rule_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    source_order_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    member_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    activation_logs JSONB NOT NULL DEFAULT '[]'::jsonb,
    status_logs JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_member_annual_card_status CHECK (status IN ('PENDING_ACTIVATION', 'ACTIVE', 'EXPIRED', 'VOID', 'REFUNDED'))
);

COMMENT ON TABLE member_annual_card IS '会员年卡资产表';
COMMENT ON COLUMN member_annual_card.status IS 'PENDING_ACTIVATION/ACTIVE/EXPIRED/VOID/REFUNDED';
COMMENT ON COLUMN member_annual_card.card_rule_snapshot IS '年卡商品规则快照';

CREATE INDEX IF NOT EXISTS idx_member_annual_card_member_status
    ON member_annual_card (member_no, status, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_member_annual_card_external_user
    ON member_annual_card (external_user_id, status, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_member_annual_card_order
    ON member_annual_card (order_no, order_item_no)
    WHERE deleted = FALSE;

ALTER TABLE member_annual_card
    DROP CONSTRAINT IF EXISTS uk_member_annual_card_order_item;

ALTER TABLE member_annual_card
    ADD CONSTRAINT uk_member_annual_card_order_item UNIQUE (order_no, order_item_no);

CREATE INDEX IF NOT EXISTS idx_member_annual_card_holder_mobile
    ON member_annual_card (holder_mobile)
    WHERE deleted = FALSE;
