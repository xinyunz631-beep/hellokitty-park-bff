CREATE OR REPLACE FUNCTION pg_temp.hkp_base32_encode(input_value BIGINT, width INTEGER)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    alphabet CONSTANT TEXT := '23456789ABCDEFGHJKLMNPQRSTUVWXYZ';
    remaining BIGINT := GREATEST(input_value, 0);
    index INTEGER;
    result TEXT := '';
BEGIN
    FOR index IN 1..width LOOP
        result := SUBSTR(alphabet, (remaining % 32)::INTEGER + 1, 1) || result;
        remaining := FLOOR(remaining / 32)::BIGINT;
    END LOOP;
    RETURN result;
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_hash_base32(seed TEXT, width INTEGER)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    alphabet CONSTANT TEXT := '23456789ABCDEFGHJKLMNPQRSTUVWXYZ';
    digest BYTEA;
    index INTEGER;
    result TEXT := '';
BEGIN
    FOR index IN 0..(width - 1) LOOP
        digest := DECODE(MD5(seed || ':' || index), 'hex');
        result := result || SUBSTR(alphabet, (GET_BYTE(digest, index % 16) % 32) + 1, 1);
    END LOOP;
    RETURN result;
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_check_char(body TEXT)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    alphabet CONSTANT TEXT := '23456789ABCDEFGHJKLMNPQRSTUVWXYZ';
    index INTEGER;
    checksum BIGINT := 0;
BEGIN
    FOR index IN 1..LENGTH(body) LOOP
        checksum := checksum + ASCII(SUBSTR(body, index, 1)) * (index + 2);
    END LOOP;
    RETURN SUBSTR(alphabet, (checksum % 32)::INTEGER + 1, 1);
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_is_new_coupon_no(value TEXT)
RETURNS BOOLEAN
LANGUAGE SQL
AS $$
    SELECT value IS NOT NULL
       AND UPPER(BTRIM(value)) ~ '^CP[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{22}$'
       AND pg_temp.hkp_check_char(SUBSTR(UPPER(BTRIM(value)), 1, LENGTH(BTRIM(value)) - 1)) = RIGHT(UPPER(BTRIM(value)), 1)
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_is_new_member_no(value TEXT)
RETURNS BOOLEAN
LANGUAGE SQL
AS $$
    SELECT value IS NOT NULL
       AND UPPER(BTRIM(value)) ~ '^MBR[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{17}$'
       AND pg_temp.hkp_check_char(SUBSTR(UPPER(BTRIM(value)), 1, LENGTH(BTRIM(value)) - 1)) = RIGHT(UPPER(BTRIM(value)), 1)
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_new_coupon_no(seed TEXT, sequence_no BIGINT)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    body TEXT;
BEGIN
    body := 'CP'
        || pg_temp.hkp_base32_encode(1700000000000 + sequence_no, 9)
        || pg_temp.hkp_hash_base32(seed || ':' || sequence_no, 12);
    RETURN body || pg_temp.hkp_check_char(body);
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_new_member_no(seed TEXT, sequence_no BIGINT)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    body TEXT;
BEGIN
    body := 'MBR' || pg_temp.hkp_hash_base32(seed || ':' || sequence_no, 16);
    RETURN body || pg_temp.hkp_check_char(body);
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

ALTER TABLE promotion_refund_return_operation
    ADD COLUMN IF NOT EXISTS pending_review_coupon_nos TEXT NOT NULL DEFAULT '[]',
    ADD COLUMN IF NOT EXISTS not_returned_coupon_nos TEXT NOT NULL DEFAULT '[]';

CREATE TEMP TABLE hkp_coupon_no_cleanup_source (
    old_coupon_no TEXT PRIMARY KEY
);

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(coupon_instance_no)
  FROM crm_member_coupon_instance
 WHERE BTRIM(coupon_instance_no) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(coupon_instance_no)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(coupon_code)
  FROM crm_member_coupon_instance
 WHERE BTRIM(coupon_code) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(coupon_code)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(coupon_instance_no)
  FROM crm_coupon_issue_recipient
 WHERE BTRIM(coupon_instance_no) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(coupon_instance_no)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(coupon_instance_no)
  FROM crm_coupon_issue_flow_log
 WHERE BTRIM(coupon_instance_no) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(coupon_instance_no)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(coupon_no)
  FROM promotion_member_coupon
 WHERE BTRIM(coupon_no) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(coupon_no)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(coupon_no)
  FROM promotion_coupon_exchange_code
 WHERE BTRIM(COALESCE(coupon_no, '')) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(coupon_no)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(coupon_no)
  FROM promotion_budget_log
 WHERE BTRIM(COALESCE(coupon_no, '')) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(coupon_no)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM promotion_snapshot
 CROSS JOIN LATERAL pg_temp.hkp_jsonb_text_array_values(selected_coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM park_order
 CROSS JOIN LATERAL pg_temp.hkp_jsonb_text_array_values(selected_coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM admin_marketing_new_user_gift_record
 CROSS JOIN LATERAL pg_temp.hkp_jsonb_text_array_values(coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM promotion_refund_return_operation
 CROSS JOIN LATERAL pg_temp.hkp_text_json_array_values(request_coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM promotion_refund_return_operation
 CROSS JOIN LATERAL pg_temp.hkp_text_json_array_values(returned_coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM promotion_refund_return_operation
 CROSS JOIN LATERAL pg_temp.hkp_text_json_array_values(pending_review_coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(value)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_coupon_no_cleanup_source (old_coupon_no)
SELECT DISTINCT BTRIM(value)
  FROM promotion_refund_return_operation
 CROSS JOIN LATERAL pg_temp.hkp_text_json_array_values(not_returned_coupon_nos) AS coupon_value(value)
 WHERE BTRIM(value) <> ''
   AND NOT pg_temp.hkp_is_new_coupon_no(value)
ON CONFLICT DO NOTHING;

CREATE TEMP TABLE hkp_coupon_no_cleanup_map AS
WITH numbered AS (
    SELECT old_coupon_no,
           ROW_NUMBER() OVER (ORDER BY old_coupon_no) AS row_no
      FROM hkp_coupon_no_cleanup_source
)
SELECT old_coupon_no,
       pg_temp.hkp_new_coupon_no(old_coupon_no, row_no) AS new_coupon_no
  FROM numbered;

ALTER TABLE hkp_coupon_no_cleanup_map
    ADD PRIMARY KEY (old_coupon_no);

CREATE UNIQUE INDEX uk_hkp_coupon_no_cleanup_map_new
    ON hkp_coupon_no_cleanup_map (new_coupon_no);

CREATE OR REPLACE FUNCTION pg_temp.hkp_replace_coupon_jsonb_array(source JSONB)
RETURNS JSONB
LANGUAGE plpgsql
AS $$
DECLARE
    result JSONB;
BEGIN
    IF source IS NULL OR JSONB_TYPEOF(source) <> 'array' THEN
        RETURN source;
    END IF;
    SELECT COALESCE(JSONB_AGG(TO_JSONB(COALESCE(mapping.new_coupon_no, element.value)) ORDER BY element.ordinality), '[]'::JSONB)
      INTO result
      FROM JSONB_ARRAY_ELEMENTS_TEXT(source) WITH ORDINALITY AS element(value, ordinality)
      LEFT JOIN hkp_coupon_no_cleanup_map mapping ON mapping.old_coupon_no = element.value;
    RETURN result;
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_replace_coupon_text_array(source TEXT)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    parsed JSONB;
BEGIN
    IF source IS NULL OR BTRIM(source) = '' THEN
        RETURN source;
    END IF;
    parsed := source::JSONB;
    IF JSONB_TYPEOF(parsed) <> 'array' THEN
        RETURN source;
    END IF;
    RETURN pg_temp.hkp_replace_coupon_jsonb_array(parsed)::TEXT;
EXCEPTION WHEN OTHERS THEN
    RETURN source;
END;
$$;

UPDATE crm_member_coupon_instance target
   SET coupon_instance_no = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_cleanup_map mapping
 WHERE target.coupon_instance_no = mapping.old_coupon_no;

UPDATE crm_member_coupon_instance target
   SET coupon_code = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_cleanup_map mapping
 WHERE target.coupon_code = mapping.old_coupon_no;

UPDATE crm_coupon_issue_recipient target
   SET coupon_instance_no = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_cleanup_map mapping
 WHERE target.coupon_instance_no = mapping.old_coupon_no;

UPDATE crm_coupon_issue_flow_log target
   SET coupon_instance_no = mapping.new_coupon_no
  FROM hkp_coupon_no_cleanup_map mapping
 WHERE target.coupon_instance_no = mapping.old_coupon_no;

UPDATE promotion_member_coupon target
   SET coupon_no = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_cleanup_map mapping
 WHERE target.coupon_no = mapping.old_coupon_no;

UPDATE promotion_coupon_exchange_code target
   SET coupon_no = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_no_cleanup_map mapping
 WHERE target.coupon_no = mapping.old_coupon_no;

UPDATE promotion_budget_log target
   SET coupon_no = mapping.new_coupon_no
  FROM hkp_coupon_no_cleanup_map mapping
 WHERE target.coupon_no = mapping.old_coupon_no;

UPDATE admin_coupon_verification target
   SET coupon_code = mapping.new_coupon_no,
       updated_at = CURRENT_TIMESTAMP
  FROM hkp_coupon_no_cleanup_map mapping
 WHERE target.coupon_code = mapping.old_coupon_no;

UPDATE promotion_snapshot target
   SET selected_coupon_nos = pg_temp.hkp_replace_coupon_jsonb_array(target.selected_coupon_nos),
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
 WHERE EXISTS (
       SELECT 1
         FROM pg_temp.hkp_jsonb_text_array_values(target.selected_coupon_nos) AS coupon_value(value)
         JOIN hkp_coupon_no_cleanup_map mapping ON mapping.old_coupon_no = coupon_value.value
);

UPDATE park_order target
   SET selected_coupon_nos = pg_temp.hkp_replace_coupon_jsonb_array(target.selected_coupon_nos),
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
 WHERE EXISTS (
       SELECT 1
         FROM pg_temp.hkp_jsonb_text_array_values(target.selected_coupon_nos) AS coupon_value(value)
         JOIN hkp_coupon_no_cleanup_map mapping ON mapping.old_coupon_no = coupon_value.value
);

UPDATE admin_marketing_new_user_gift_record target
   SET coupon_nos = pg_temp.hkp_replace_coupon_jsonb_array(target.coupon_nos),
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
 WHERE EXISTS (
       SELECT 1
         FROM pg_temp.hkp_jsonb_text_array_values(target.coupon_nos) AS coupon_value(value)
         JOIN hkp_coupon_no_cleanup_map mapping ON mapping.old_coupon_no = coupon_value.value
);

UPDATE promotion_refund_return_operation target
   SET request_coupon_nos = pg_temp.hkp_replace_coupon_text_array(target.request_coupon_nos),
       returned_coupon_nos = pg_temp.hkp_replace_coupon_text_array(target.returned_coupon_nos),
       pending_review_coupon_nos = pg_temp.hkp_replace_coupon_text_array(target.pending_review_coupon_nos),
       not_returned_coupon_nos = pg_temp.hkp_replace_coupon_text_array(target.not_returned_coupon_nos),
       updated_at = CURRENT_TIMESTAMP
 WHERE EXISTS (
       SELECT 1
         FROM (
               SELECT value FROM pg_temp.hkp_text_json_array_values(target.request_coupon_nos)
               UNION ALL
               SELECT value FROM pg_temp.hkp_text_json_array_values(target.returned_coupon_nos)
               UNION ALL
               SELECT value FROM pg_temp.hkp_text_json_array_values(target.pending_review_coupon_nos)
               UNION ALL
               SELECT value FROM pg_temp.hkp_text_json_array_values(target.not_returned_coupon_nos)
         ) combined_coupon_values
         JOIN hkp_coupon_no_cleanup_map mapping ON mapping.old_coupon_no = combined_coupon_values.value
);

CREATE TEMP TABLE hkp_member_no_cleanup_source (
    old_member_no TEXT PRIMARY KEY
);

INSERT INTO hkp_member_no_cleanup_source (old_member_no)
SELECT DISTINCT BTRIM(member_no)
  FROM crm_member_profile
 WHERE BTRIM(member_no) <> ''
   AND NOT pg_temp.hkp_is_new_member_no(member_no)
ON CONFLICT DO NOTHING;

INSERT INTO hkp_member_no_cleanup_source (old_member_no)
SELECT DISTINCT BTRIM(member_no)
  FROM crm_legacy_member_bind
 WHERE BTRIM(member_no) <> ''
   AND NOT pg_temp.hkp_is_new_member_no(member_no)
ON CONFLICT DO NOTHING;

CREATE TEMP TABLE hkp_member_no_cleanup_map AS
WITH numbered AS (
    SELECT old_member_no,
           ROW_NUMBER() OVER (ORDER BY old_member_no) AS row_no
      FROM hkp_member_no_cleanup_source
)
SELECT old_member_no,
       pg_temp.hkp_new_member_no(old_member_no, row_no) AS new_member_no
  FROM numbered;

ALTER TABLE hkp_member_no_cleanup_map
    ADD PRIMARY KEY (old_member_no);

CREATE UNIQUE INDEX uk_hkp_member_no_cleanup_map_new
    ON hkp_member_no_cleanup_map (new_member_no);

UPDATE crm_member_profile target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE crm_member_stat target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE crm_member_address target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE crm_member_coupon_instance target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE crm_coupon_issue_recipient target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE admin_member_profile_operation_log target
   SET member_no = mapping.new_member_no
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE admin_member_growth_record target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE admin_member_code_writeoff target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE admin_ticket_instance target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE admin_marketing_new_user_gift_record target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE member_annual_card target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE member_annual_card target
   SET user_id = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.user_id = mapping.old_member_no;

UPDATE park_order target
   SET user_id = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.user_id = mapping.old_member_no;

UPDATE promotion_member_coupon target
   SET user_id = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.user_id = mapping.old_member_no;

UPDATE promotion_snapshot target
   SET user_id = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.user_id = mapping.old_member_no;

UPDATE promotion_budget_log target
   SET user_id = mapping.new_member_no
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.user_id = mapping.old_member_no;

UPDATE promotion_refund_return_operation target
   SET user_id = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.user_id = mapping.old_member_no;

UPDATE crm_member_favorite_product target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE crm_legacy_member_bind target
   SET member_no = mapping.new_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.member_no = mapping.old_member_no;

UPDATE crm_member_phone_dedup_audit target
   SET survivor_member_no = mapping.new_member_no
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.survivor_member_no = mapping.old_member_no;

UPDATE crm_member_phone_dedup_audit target
   SET duplicate_member_no = mapping.new_member_no
  FROM hkp_member_no_cleanup_map mapping
 WHERE target.duplicate_member_no = mapping.old_member_no;
