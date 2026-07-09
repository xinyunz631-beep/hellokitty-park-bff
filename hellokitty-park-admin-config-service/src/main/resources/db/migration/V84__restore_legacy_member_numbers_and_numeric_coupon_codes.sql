CREATE OR REPLACE FUNCTION pg_temp.hkp_numeric_check_digit(body TEXT)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    idx INTEGER;
    digit INTEGER;
    checksum INTEGER := 0;
    double_digit BOOLEAN := TRUE;
BEGIN
    FOR idx IN REVERSE LENGTH(body)..1 LOOP
        digit := ASCII(SUBSTR(body, idx, 1)) - ASCII('0');
        IF double_digit THEN
            digit := digit * 2;
            IF digit > 9 THEN
                digit := digit - 9;
            END IF;
        END IF;
        checksum := checksum + digit;
        double_digit := NOT double_digit;
    END LOOP;
    RETURN ((10 - (checksum % 10)) % 10)::TEXT;
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_is_numeric_public_no(value TEXT)
RETURNS BOOLEAN
LANGUAGE SQL
AS $$
    SELECT value IS NOT NULL
       AND BTRIM(value) ~ '^[0-9]{12,16}$'
       AND pg_temp.hkp_numeric_check_digit(SUBSTR(BTRIM(value), 1, LENGTH(BTRIM(value)) - 1)) = RIGHT(BTRIM(value), 1)
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_channel_digit(platform TEXT, app_id TEXT)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    normalized TEXT := UPPER(COALESCE(platform, '') || ':' || COALESCE(app_id, ''));
BEGIN
    IF normalized ~ '(WECHAT|WX|MINI)' THEN
        RETURN '1';
    ELSIF normalized ~ '(ALIPAY|ALI)' THEN
        RETURN '2';
    ELSIF normalized ~ '(POS|STORE|OFFLINE)' THEN
        RETURN '3';
    ELSIF normalized ~ '(ADMIN|MANUAL)' THEN
        RETURN '4';
    ELSIF normalized ~ 'LEGACY' THEN
        RETURN '8';
    END IF;
    RETURN '9';
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_numeric_public_no(type_digit TEXT, business_date TIMESTAMPTZ, sequence_no BIGINT)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    body TEXT;
BEGIN
    body := LEFT(COALESCE(NULLIF(REGEXP_REPLACE(type_digit, '[^0-9]', '', 'g'), ''), '9'), 1)
        || TO_CHAR(COALESCE(business_date, CURRENT_TIMESTAMP) AT TIME ZONE 'Asia/Shanghai', 'YYMMDD')
        || '0'
        || LPAD((sequence_no % 10000000)::TEXT, 7, '0');
    RETURN body || pg_temp.hkp_numeric_check_digit(body);
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_jsonb_text_array_values(source JSONB)
RETURNS TABLE(value TEXT)
LANGUAGE plpgsql
AS $$
BEGIN
    IF source IS NULL OR JSONB_TYPEOF(source) <> 'array' THEN
        RETURN;
    END IF;
    RETURN QUERY SELECT element.value FROM JSONB_ARRAY_ELEMENTS_TEXT(source) AS element(value);
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_text_json_array_values(source TEXT)
RETURNS TABLE(value TEXT)
LANGUAGE plpgsql
AS $$
DECLARE
    parsed JSONB;
BEGIN
    IF source IS NULL OR BTRIM(source) = '' THEN
        RETURN;
    END IF;
    parsed := source::JSONB;
    IF JSONB_TYPEOF(parsed) <> 'array' THEN
        RETURN;
    END IF;
    RETURN QUERY SELECT element.value FROM JSONB_ARRAY_ELEMENTS_TEXT(parsed) AS element(value);
EXCEPTION WHEN OTHERS THEN
    RETURN;
END;
$$;

DO $$
BEGIN
    IF TO_REGCLASS('crm_member_profile') IS NULL THEN
        CREATE TEMP TABLE crm_member_profile (
            member_no TEXT,
            platform TEXT,
            app_id TEXT,
            external_user_id TEXT,
            created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
            updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
            version INTEGER DEFAULT 0
        );
    END IF;

    IF TO_REGCLASS('crm_member_stat') IS NULL THEN
        CREATE TEMP TABLE crm_member_stat (member_no TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP, version INTEGER DEFAULT 0);
    END IF;

    IF TO_REGCLASS('crm_member_address') IS NULL THEN
        CREATE TEMP TABLE crm_member_address (member_no TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP, version INTEGER DEFAULT 0);
    END IF;

    IF TO_REGCLASS('crm_member_coupon_instance') IS NULL THEN
        CREATE TEMP TABLE crm_member_coupon_instance (
            coupon_instance_no TEXT,
            coupon_code TEXT DEFAULT '',
            member_no TEXT,
            extra_payload JSONB DEFAULT '{}'::JSONB,
            updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
            version INTEGER DEFAULT 0
        );
    END IF;

    IF TO_REGCLASS('crm_coupon_issue_recipient') IS NULL THEN
        CREATE TEMP TABLE crm_coupon_issue_recipient (
            coupon_instance_no TEXT DEFAULT '',
            member_no TEXT DEFAULT '',
            metadata JSONB DEFAULT '{}'::JSONB,
            updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
            version INTEGER DEFAULT 0
        );
    END IF;

    IF TO_REGCLASS('crm_coupon_issue_flow_log') IS NULL THEN
        CREATE TEMP TABLE crm_coupon_issue_flow_log (coupon_instance_no TEXT DEFAULT '');
    END IF;

    IF TO_REGCLASS('admin_member_profile_operation_log') IS NULL THEN
        CREATE TEMP TABLE admin_member_profile_operation_log (member_no TEXT);
    END IF;

    IF TO_REGCLASS('admin_member_growth_record') IS NULL THEN
        CREATE TEMP TABLE admin_member_growth_record (member_no TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP, version INTEGER DEFAULT 0);
    END IF;

    IF TO_REGCLASS('admin_member_code_writeoff') IS NULL THEN
        CREATE TEMP TABLE admin_member_code_writeoff (member_no TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP, version INTEGER DEFAULT 0);
    END IF;

    IF TO_REGCLASS('admin_ticket_instance') IS NULL THEN
        CREATE TEMP TABLE admin_ticket_instance (member_no TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP, version INTEGER DEFAULT 0);
    END IF;

    IF TO_REGCLASS('admin_marketing_new_user_gift_record') IS NULL THEN
        CREATE TEMP TABLE admin_marketing_new_user_gift_record (
            member_no TEXT,
            coupon_nos JSONB DEFAULT '[]'::JSONB,
            payload JSONB DEFAULT '{}'::JSONB,
            updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
            version INTEGER DEFAULT 0
        );
    END IF;

    IF TO_REGCLASS('member_annual_card') IS NULL THEN
        CREATE TEMP TABLE member_annual_card (member_no TEXT, user_id TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP, version INTEGER DEFAULT 0);
    END IF;

    IF TO_REGCLASS('park_order') IS NULL THEN
        CREATE TEMP TABLE park_order (
            user_id TEXT,
            selected_coupon_nos JSONB DEFAULT '[]'::JSONB,
            context_payload JSONB DEFAULT '{}'::JSONB,
            updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
            version INTEGER DEFAULT 0
        );
    END IF;

    IF TO_REGCLASS('promotion_member_coupon') IS NULL THEN
        CREATE TEMP TABLE promotion_member_coupon (coupon_no TEXT, user_id TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP, version INTEGER DEFAULT 0);
    END IF;

    IF TO_REGCLASS('promotion_snapshot') IS NULL THEN
        CREATE TEMP TABLE promotion_snapshot (
            user_id TEXT,
            selected_coupon_nos JSONB DEFAULT '[]'::JSONB,
            applied_discounts JSONB DEFAULT '[]'::JSONB,
            item_allocations JSONB DEFAULT '[]'::JSONB,
            mutual_exclusion_payload JSONB DEFAULT '[]'::JSONB,
            request_payload JSONB DEFAULT '{}'::JSONB,
            response_payload JSONB DEFAULT '{}'::JSONB,
            updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
            version INTEGER DEFAULT 0
        );
    END IF;

    IF TO_REGCLASS('promotion_budget_log') IS NULL THEN
        CREATE TEMP TABLE promotion_budget_log (coupon_no TEXT, user_id TEXT);
    END IF;

    IF TO_REGCLASS('promotion_refund_return_operation') IS NULL THEN
        CREATE TEMP TABLE promotion_refund_return_operation (
            user_id TEXT,
            request_coupon_nos TEXT DEFAULT '[]',
            returned_coupon_nos TEXT DEFAULT '[]',
            pending_review_coupon_nos TEXT DEFAULT '[]',
            not_returned_coupon_nos TEXT DEFAULT '[]',
            updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
        );
    END IF;

    IF TO_REGCLASS('crm_member_favorite_product') IS NULL THEN
        CREATE TEMP TABLE crm_member_favorite_product (member_no TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP, version INTEGER DEFAULT 0);
    END IF;

    IF TO_REGCLASS('crm_legacy_member_bind') IS NULL THEN
        CREATE TEMP TABLE crm_legacy_member_bind (member_no TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP, version INTEGER DEFAULT 0);
    END IF;

    IF TO_REGCLASS('crm_member_phone_dedup_audit') IS NULL THEN
        CREATE TEMP TABLE crm_member_phone_dedup_audit (survivor_member_no TEXT, duplicate_member_no TEXT);
    END IF;

    IF TO_REGCLASS('thirdparty_pos_mobile_order') IS NULL THEN
        CREATE TEMP TABLE thirdparty_pos_mobile_order (member_no TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP);
    END IF;

    IF TO_REGCLASS('promotion_coupon_exchange_code') IS NULL THEN
        CREATE TEMP TABLE promotion_coupon_exchange_code (
            coupon_no TEXT,
            exchange_code TEXT,
            updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
            version INTEGER DEFAULT 0
        );
    END IF;

    IF TO_REGCLASS('promotion_coupon_claim_operation') IS NULL THEN
        CREATE TEMP TABLE promotion_coupon_claim_operation (coupon_no TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP, version INTEGER DEFAULT 0);
    END IF;

    IF TO_REGCLASS('admin_coupon_verification') IS NULL THEN
        CREATE TEMP TABLE admin_coupon_verification (coupon_code TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP, version INTEGER DEFAULT 0);
    END IF;

    IF TO_REGCLASS('admin_third_party_coupon_code') IS NULL THEN
        CREATE TEMP TABLE admin_third_party_coupon_code (coupon_code TEXT, updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP, version INTEGER DEFAULT 0);
    END IF;
END;
$$;

DROP TABLE IF EXISTS pg_temp.hkp_member_no_numeric_cleanup_map;
DROP TABLE IF EXISTS pg_temp.hkp_coupon_no_numeric_cleanup_source;
DROP TABLE IF EXISTS pg_temp.hkp_coupon_no_numeric_cleanup_map;

CREATE TEMP TABLE hkp_member_no_numeric_cleanup_map AS
WITH legacy_members AS (
    SELECT p.member_no AS old_member_no,
           BTRIM(REGEXP_REPLACE(p.external_user_id, '^LEGACY:', '')) AS new_member_no,
           p.created_at,
           0::BIGINT AS sort_group
      FROM crm_member_profile p
     WHERE p.app_id = 'LEGACY_IMPORT'
       AND p.external_user_id LIKE 'LEGACY:%'
       AND BTRIM(REGEXP_REPLACE(p.external_user_id, '^LEGACY:', '')) <> ''
       AND p.member_no <> BTRIM(REGEXP_REPLACE(p.external_user_id, '^LEGACY:', ''))
),
online_members AS (
    SELECT p.member_no AS old_member_no,
           pg_temp.hkp_numeric_public_no(
               pg_temp.hkp_channel_digit(p.platform, p.app_id),
               p.created_at,
               ROW_NUMBER() OVER (ORDER BY p.created_at, p.member_no)
           ) AS new_member_no,
           p.created_at,
           1::BIGINT AS sort_group
      FROM crm_member_profile p
     WHERE p.member_no ~ '[A-Za-z]'
       AND NOT (p.app_id = 'LEGACY_IMPORT' AND p.external_user_id LIKE 'LEGACY:%')
),
identity_member_refs AS (
    SELECT DISTINCT pos.member_no AS old_member_no,
           profile.member_no AS new_member_no,
           pos.created_at,
           2::BIGINT AS sort_group
      FROM thirdparty_pos_mobile_order pos
      JOIN crm_member_profile profile ON profile.external_user_id = pos.user_id
     WHERE pos.member_no ~ '[A-Za-z]'
       AND profile.member_no !~ '[A-Za-z]'
),
orphan_member_refs AS (
    SELECT stat.member_no AS old_member_no,
           pg_temp.hkp_numeric_public_no(
               '9',
               stat.created_at,
               9000000 + ROW_NUMBER() OVER (ORDER BY stat.created_at, stat.member_no)
           ) AS new_member_no,
           stat.created_at,
           3::BIGINT AS sort_group
      FROM crm_member_stat stat
      LEFT JOIN crm_member_profile profile ON profile.member_no = stat.member_no
     WHERE profile.member_no IS NULL
       AND stat.member_no ~ '[A-Za-z]'
)
SELECT old_member_no, new_member_no, created_at, sort_group
  FROM legacy_members
UNION ALL
SELECT old_member_no, new_member_no, created_at, sort_group
  FROM online_members
UNION ALL
SELECT old_member_no, new_member_no, created_at, sort_group
  FROM identity_member_refs
UNION ALL
SELECT old_member_no, new_member_no, created_at, sort_group
  FROM orphan_member_refs;

ALTER TABLE hkp_member_no_numeric_cleanup_map
    ADD PRIMARY KEY (old_member_no);

CREATE UNIQUE INDEX uk_hkp_member_no_numeric_cleanup_new
    ON hkp_member_no_numeric_cleanup_map (new_member_no);

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
          FROM hkp_member_no_numeric_cleanup_map mapping
          JOIN crm_member_profile profile ON profile.member_no = mapping.new_member_no
         WHERE profile.member_no <> mapping.old_member_no
    ) THEN
        RAISE EXCEPTION 'member_no cleanup target conflicts with existing crm_member_profile.member_no';
    END IF;
END;
$$;

UPDATE crm_member_profile target
   SET member_no = mapping.new_member_no,
       external_user_id = CASE
           WHEN target.external_user_id LIKE 'UNBOUND:' || mapping.old_member_no || ':%'
               THEN REPLACE(target.external_user_id, 'UNBOUND:' || mapping.old_member_no || ':', 'UNBOUND:' || mapping.new_member_no || ':')
           WHEN target.external_user_id LIKE 'MERGED:' || mapping.old_member_no || ':%'
               THEN REPLACE(target.external_user_id, 'MERGED:' || mapping.old_member_no || ':', 'MERGED:' || mapping.new_member_no || ':')
           ELSE target.external_user_id
       END,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE crm_member_stat target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE crm_member_address target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE crm_member_coupon_instance target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE crm_coupon_issue_recipient target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE admin_member_profile_operation_log target
   SET member_no = mapping.new_member_no
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE admin_member_growth_record target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE admin_member_code_writeoff target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE admin_ticket_instance target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE admin_marketing_new_user_gift_record target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE member_annual_card target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE member_annual_card target
   SET user_id = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.user_id = mapping.old_member_no;

UPDATE park_order target
   SET user_id = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.user_id = mapping.old_member_no;

UPDATE promotion_member_coupon target
   SET user_id = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.user_id = mapping.old_member_no;

UPDATE promotion_snapshot target
   SET user_id = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.user_id = mapping.old_member_no;

UPDATE promotion_budget_log target
   SET user_id = mapping.new_member_no
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.user_id = mapping.old_member_no;

UPDATE promotion_refund_return_operation target
   SET user_id = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.user_id = mapping.old_member_no;

UPDATE crm_member_favorite_product target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE crm_legacy_member_bind target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE crm_member_phone_dedup_audit target
   SET survivor_member_no = mapping.new_member_no
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.survivor_member_no = mapping.old_member_no;

UPDATE crm_member_phone_dedup_audit target
   SET duplicate_member_no = mapping.new_member_no
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.duplicate_member_no = mapping.old_member_no;

UPDATE thirdparty_pos_mobile_order target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP
  FROM hkp_member_no_numeric_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

CREATE TEMP TABLE hkp_coupon_no_numeric_cleanup_source (
    old_coupon_no TEXT PRIMARY KEY
);

INSERT INTO hkp_coupon_no_numeric_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM (
        SELECT coupon_instance_no AS value FROM crm_member_coupon_instance
        UNION ALL SELECT coupon_code FROM crm_member_coupon_instance
        UNION ALL SELECT coupon_instance_no FROM crm_coupon_issue_recipient
        UNION ALL SELECT coupon_instance_no FROM crm_coupon_issue_flow_log
        UNION ALL SELECT coupon_no FROM promotion_member_coupon
        UNION ALL SELECT coupon_no FROM promotion_coupon_exchange_code
        UNION ALL SELECT exchange_code FROM promotion_coupon_exchange_code
        UNION ALL SELECT coupon_no FROM promotion_budget_log
        UNION ALL SELECT coupon_no FROM promotion_coupon_claim_operation
        UNION ALL SELECT coupon_code FROM admin_coupon_verification
        UNION ALL SELECT coupon_code FROM admin_third_party_coupon_code
    ) source
 WHERE BTRIM(COALESCE(value, '')) <> ''
   AND NOT pg_temp.hkp_is_numeric_public_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_numeric_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM promotion_snapshot snapshot
 CROSS JOIN LATERAL pg_temp.hkp_jsonb_text_array_values(snapshot.selected_coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_numeric_public_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_numeric_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM park_order order_record
 CROSS JOIN LATERAL pg_temp.hkp_jsonb_text_array_values(order_record.selected_coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_numeric_public_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_numeric_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM admin_marketing_new_user_gift_record gift_record
 CROSS JOIN LATERAL pg_temp.hkp_jsonb_text_array_values(gift_record.coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_numeric_public_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_numeric_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM promotion_refund_return_operation refund_record
 CROSS JOIN LATERAL pg_temp.hkp_text_json_array_values(refund_record.request_coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_numeric_public_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_numeric_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM promotion_refund_return_operation refund_record
 CROSS JOIN LATERAL pg_temp.hkp_text_json_array_values(refund_record.returned_coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_numeric_public_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_numeric_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM promotion_refund_return_operation refund_record
 CROSS JOIN LATERAL pg_temp.hkp_text_json_array_values(refund_record.pending_review_coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_numeric_public_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_numeric_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM promotion_refund_return_operation refund_record
 CROSS JOIN LATERAL pg_temp.hkp_text_json_array_values(refund_record.not_returned_coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_numeric_public_no(value)
ON CONFLICT DO NOTHING;

CREATE TEMP TABLE hkp_coupon_no_numeric_cleanup_map AS
WITH numbered AS (
    SELECT old_coupon_no,
           ROW_NUMBER() OVER (ORDER BY old_coupon_no) AS row_no
      FROM hkp_coupon_no_numeric_cleanup_source
)
SELECT old_coupon_no,
       pg_temp.hkp_numeric_public_no('6', CURRENT_TIMESTAMP, row_no) AS new_coupon_no
  FROM numbered;

ALTER TABLE hkp_coupon_no_numeric_cleanup_map
    ADD PRIMARY KEY (old_coupon_no);

CREATE UNIQUE INDEX uk_hkp_coupon_no_numeric_cleanup_new
    ON hkp_coupon_no_numeric_cleanup_map (new_coupon_no);

CREATE OR REPLACE FUNCTION pg_temp.hkp_replace_coupon_jsonb_array(source JSONB)
RETURNS JSONB
LANGUAGE SQL
AS $$
    SELECT COALESCE(JSONB_AGG(TO_JSONB(COALESCE(mapping.new_coupon_no, element.value)) ORDER BY element.ordinality), '[]'::JSONB)
      FROM JSONB_ARRAY_ELEMENTS_TEXT(COALESCE(source, '[]'::JSONB)) WITH ORDINALITY AS element(value, ordinality)
      LEFT JOIN hkp_coupon_no_numeric_cleanup_map mapping ON mapping.old_coupon_no = element.value;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_replace_coupon_text_array(source TEXT)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    parsed JSONB;
    replaced JSONB;
BEGIN
    IF source IS NULL OR BTRIM(source) = '' THEN
        RETURN source;
    END IF;
    parsed := source::JSONB;
    IF JSONB_TYPEOF(parsed) <> 'array' THEN
        RETURN source;
    END IF;
    SELECT pg_temp.hkp_replace_coupon_jsonb_array(parsed) INTO replaced;
    RETURN replaced::TEXT;
EXCEPTION WHEN OTHERS THEN
    RETURN source;
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_replace_coupon_text_document(source TEXT)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    result TEXT := source;
    mapping RECORD;
BEGIN
    IF source IS NULL OR source = '' THEN
        RETURN source;
    END IF;
    FOR mapping IN
        SELECT old_coupon_no, new_coupon_no
          FROM hkp_coupon_no_numeric_cleanup_map
         ORDER BY LENGTH(old_coupon_no) DESC, old_coupon_no
    LOOP
        result := REPLACE(result, mapping.old_coupon_no, mapping.new_coupon_no);
    END LOOP;
    RETURN result;
END;
$$;

UPDATE crm_member_coupon_instance target
   SET coupon_instance_no = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_numeric_cleanup_map mapping
 WHERE target.coupon_instance_no = mapping.old_coupon_no;

UPDATE crm_member_coupon_instance target
   SET coupon_code = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_numeric_cleanup_map mapping
 WHERE target.coupon_code = mapping.old_coupon_no;

UPDATE crm_member_coupon_instance target
   SET extra_payload = pg_temp.hkp_replace_coupon_text_document(target.extra_payload::TEXT)::JSONB,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
 WHERE EXISTS (
       SELECT 1
         FROM hkp_coupon_no_numeric_cleanup_map mapping
        WHERE STRPOS(target.extra_payload::TEXT, mapping.old_coupon_no) > 0
);

UPDATE crm_coupon_issue_recipient target
   SET coupon_instance_no = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_numeric_cleanup_map mapping
 WHERE target.coupon_instance_no = mapping.old_coupon_no;

UPDATE crm_coupon_issue_recipient target
   SET metadata = pg_temp.hkp_replace_coupon_text_document(target.metadata::TEXT)::JSONB,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
 WHERE EXISTS (
       SELECT 1
         FROM hkp_coupon_no_numeric_cleanup_map mapping
        WHERE STRPOS(target.metadata::TEXT, mapping.old_coupon_no) > 0
);

UPDATE crm_coupon_issue_flow_log target
   SET coupon_instance_no = mapping.new_coupon_no
  FROM hkp_coupon_no_numeric_cleanup_map mapping
 WHERE target.coupon_instance_no = mapping.old_coupon_no;

UPDATE promotion_member_coupon target
   SET coupon_no = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_numeric_cleanup_map mapping
 WHERE target.coupon_no = mapping.old_coupon_no;

UPDATE promotion_coupon_exchange_code target
   SET coupon_no = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_numeric_cleanup_map mapping
 WHERE target.coupon_no = mapping.old_coupon_no;

UPDATE promotion_coupon_exchange_code target
   SET exchange_code = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_numeric_cleanup_map mapping
 WHERE target.exchange_code = mapping.old_coupon_no;

UPDATE promotion_budget_log target
   SET coupon_no = mapping.new_coupon_no
  FROM hkp_coupon_no_numeric_cleanup_map mapping
 WHERE target.coupon_no = mapping.old_coupon_no;

UPDATE promotion_coupon_claim_operation target
   SET coupon_no = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_numeric_cleanup_map mapping
 WHERE target.coupon_no = mapping.old_coupon_no;

UPDATE admin_coupon_verification target
   SET coupon_code = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP
  FROM hkp_coupon_no_numeric_cleanup_map mapping
 WHERE target.coupon_code = mapping.old_coupon_no;

UPDATE admin_third_party_coupon_code target
   SET coupon_code = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_numeric_cleanup_map mapping
 WHERE target.coupon_code = mapping.old_coupon_no;

UPDATE promotion_snapshot target
   SET selected_coupon_nos = pg_temp.hkp_replace_coupon_jsonb_array(target.selected_coupon_nos),
       applied_discounts = pg_temp.hkp_replace_coupon_text_document(target.applied_discounts::TEXT)::JSONB,
       item_allocations = pg_temp.hkp_replace_coupon_text_document(target.item_allocations::TEXT)::JSONB,
       mutual_exclusion_payload = pg_temp.hkp_replace_coupon_text_document(target.mutual_exclusion_payload::TEXT)::JSONB,
       request_payload = pg_temp.hkp_replace_coupon_text_document(target.request_payload::TEXT)::JSONB,
       response_payload = pg_temp.hkp_replace_coupon_text_document(target.response_payload::TEXT)::JSONB,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
 WHERE EXISTS (
       SELECT 1
         FROM hkp_coupon_no_numeric_cleanup_map mapping
        WHERE STRPOS(COALESCE(target.selected_coupon_nos::TEXT, ''), mapping.old_coupon_no) > 0
           OR STRPOS(COALESCE(target.applied_discounts::TEXT, ''), mapping.old_coupon_no) > 0
           OR STRPOS(COALESCE(target.item_allocations::TEXT, ''), mapping.old_coupon_no) > 0
           OR STRPOS(COALESCE(target.mutual_exclusion_payload::TEXT, ''), mapping.old_coupon_no) > 0
           OR STRPOS(COALESCE(target.request_payload::TEXT, ''), mapping.old_coupon_no) > 0
           OR STRPOS(COALESCE(target.response_payload::TEXT, ''), mapping.old_coupon_no) > 0
);

UPDATE park_order target
   SET selected_coupon_nos = pg_temp.hkp_replace_coupon_jsonb_array(target.selected_coupon_nos),
       context_payload = pg_temp.hkp_replace_coupon_text_document(target.context_payload::TEXT)::JSONB,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM (SELECT ARRAY_AGG(old_coupon_no) AS old_coupon_nos FROM hkp_coupon_no_numeric_cleanup_map) mapping_keys
 WHERE target.selected_coupon_nos ?| mapping_keys.old_coupon_nos;

UPDATE admin_marketing_new_user_gift_record target
   SET coupon_nos = pg_temp.hkp_replace_coupon_jsonb_array(target.coupon_nos),
       payload = pg_temp.hkp_replace_coupon_text_document(target.payload::TEXT)::JSONB,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
 WHERE EXISTS (
       SELECT 1
         FROM hkp_coupon_no_numeric_cleanup_map mapping
        WHERE STRPOS(COALESCE(target.coupon_nos::TEXT, ''), mapping.old_coupon_no) > 0
           OR STRPOS(COALESCE(target.payload::TEXT, ''), mapping.old_coupon_no) > 0
);

UPDATE promotion_refund_return_operation target
   SET request_coupon_nos = pg_temp.hkp_replace_coupon_text_array(target.request_coupon_nos),
       returned_coupon_nos = pg_temp.hkp_replace_coupon_text_array(target.returned_coupon_nos),
       pending_review_coupon_nos = pg_temp.hkp_replace_coupon_text_array(target.pending_review_coupon_nos),
       not_returned_coupon_nos = pg_temp.hkp_replace_coupon_text_array(target.not_returned_coupon_nos),
       updated_at = CURRENT_TIMESTAMP
 WHERE EXISTS (
       SELECT 1
         FROM hkp_coupon_no_numeric_cleanup_map mapping
        WHERE STRPOS(COALESCE(target.request_coupon_nos, ''), mapping.old_coupon_no) > 0
           OR STRPOS(COALESCE(target.returned_coupon_nos, ''), mapping.old_coupon_no) > 0
           OR STRPOS(COALESCE(target.pending_review_coupon_nos, ''), mapping.old_coupon_no) > 0
           OR STRPOS(COALESCE(target.not_returned_coupon_nos, ''), mapping.old_coupon_no) > 0
);
