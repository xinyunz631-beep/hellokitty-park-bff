CREATE OR REPLACE FUNCTION pg_temp.hkp_numeric_check_digit(body TEXT)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    idx INTEGER;
    digit INTEGER;
    total INTEGER := 0;
    doubled BOOLEAN := TRUE;
BEGIN
    FOR idx IN REVERSE length(body)..1 LOOP
        digit := substr(body, idx, 1)::INTEGER;
        IF doubled THEN
            digit := digit * 2;
            IF digit > 9 THEN
                digit := digit - 9;
            END IF;
        END IF;
        total := total + digit;
        doubled := NOT doubled;
    END LOOP;
    RETURN ((10 - (total % 10)) % 10)::TEXT;
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_numeric_public_no(type_digit TEXT, created_at TIMESTAMPTZ, sequence_value BIGINT)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    biz_time TIMESTAMPTZ := COALESCE(created_at, CURRENT_TIMESTAMP);
    body TEXT;
BEGIN
    body := type_digit
        || to_char(biz_time AT TIME ZONE 'Asia/Shanghai', 'YYMMDD')
        || '0'
        || lpad((sequence_value % 10000000)::TEXT, 7, '0');
    RETURN body || pg_temp.hkp_numeric_check_digit(body);
END;
$$;

DROP TABLE IF EXISTS hkp_coupon_template_no_cleanup_source;
DROP TABLE IF EXISTS hkp_coupon_template_no_cleanup_map;

CREATE TEMP TABLE hkp_coupon_template_no_cleanup_source (
    old_no TEXT NOT NULL,
    created_at TIMESTAMPTZ
) ON COMMIT DROP;

INSERT INTO hkp_coupon_template_no_cleanup_source (old_no, created_at)
SELECT record_id, created_at
  FROM admin_marketing_coupon_template
 WHERE COALESCE(record_id, '') <> ''
   AND record_id !~ '^[0-9]{12,16}$'
UNION ALL
SELECT payload ->> 'couponTemplateId', created_at
  FROM admin_marketing_coupon_template
 WHERE COALESCE(payload ->> 'couponTemplateId', '') <> ''
   AND payload ->> 'couponTemplateId' !~ '^[0-9]{12,16}$'
UNION ALL
SELECT payload ->> 'couponCode', created_at
  FROM admin_marketing_coupon_template
 WHERE COALESCE(payload ->> 'couponCode', '') <> ''
   AND payload ->> 'couponCode' !~ '^[0-9]{12,16}$'
UNION ALL
SELECT template_no, created_at
  FROM promotion_coupon_template
 WHERE COALESCE(template_no, '') <> ''
   AND template_no !~ '^[0-9]{12,16}$'
UNION ALL
SELECT template_no, created_at
  FROM promotion_member_coupon
 WHERE COALESCE(template_no, '') <> ''
   AND template_no !~ '^[0-9]{12,16}$'
UNION ALL
SELECT template_no, created_at
  FROM promotion_coupon_exchange_code
 WHERE COALESCE(template_no, '') <> ''
   AND template_no !~ '^[0-9]{12,16}$'
UNION ALL
SELECT template_no, created_at
  FROM crm_member_coupon_instance
 WHERE COALESCE(template_no, '') <> ''
   AND template_no !~ '^[0-9]{12,16}$'
UNION ALL
SELECT template_no, created_at
  FROM crm_coupon_issue_task
 WHERE COALESCE(template_no, '') <> ''
   AND template_no !~ '^[0-9]{12,16}$'
UNION ALL
SELECT template_no, created_at
  FROM crm_coupon_issue_recipient
 WHERE COALESCE(template_no, '') <> ''
   AND template_no !~ '^[0-9]{12,16}$'
UNION ALL
SELECT template_no, created_at
  FROM promotion_coupon_claim_operation
 WHERE COALESCE(template_no, '') <> ''
   AND template_no !~ '^[0-9]{12,16}$'
UNION ALL
SELECT value, created_at
  FROM crm_member_benefit,
       LATERAL jsonb_array_elements_text(linked_coupon_template_ids) AS refs(value)
 WHERE COALESCE(value, '') <> ''
   AND value !~ '^[0-9]{12,16}$'
UNION ALL
SELECT value, created_at
  FROM admin_mall_gift_rule,
       LATERAL jsonb_array_elements_text(coupon_template_ids) AS refs(value)
 WHERE COALESCE(value, '') <> ''
   AND value !~ '^[0-9]{12,16}$'
UNION ALL
SELECT value #>> '{}', created_at
  FROM admin_marketing_coupon_code,
       LATERAL jsonb_path_query(payload, '$.** ? (@.type() == "string")') AS refs(value)
 WHERE value #>> '{}' ~ '(coupon_|TPL_|EXCHANGE|KCOIN_|PARK_TICKET|uat_)'
   AND value #>> '{}' !~ '^[0-9]{12,16}$'
UNION ALL
SELECT value #>> '{}', created_at
  FROM admin_marketing_coupon_batch,
       LATERAL jsonb_path_query(payload, '$.** ? (@.type() == "string")') AS refs(value)
 WHERE value #>> '{}' ~ '(coupon_|TPL_|EXCHANGE|KCOIN_|PARK_TICKET|uat_)'
   AND value #>> '{}' !~ '^[0-9]{12,16}$'
UNION ALL
SELECT value #>> '{}', created_at
  FROM admin_marketing_claim_activity,
       LATERAL jsonb_path_query(payload, '$.** ? (@.type() == "string")') AS refs(value)
 WHERE value #>> '{}' ~ '(coupon_|TPL_|EXCHANGE|KCOIN_|PARK_TICKET|uat_)'
   AND value #>> '{}' !~ '^[0-9]{12,16}$'
UNION ALL
SELECT value #>> '{}', created_at
  FROM admin_marketing_issue_task,
       LATERAL jsonb_path_query(payload, '$.** ? (@.type() == "string")') AS refs(value)
 WHERE value #>> '{}' ~ '(coupon_|TPL_|EXCHANGE|KCOIN_|PARK_TICKET|uat_)'
   AND value #>> '{}' !~ '^[0-9]{12,16}$'
UNION ALL
SELECT value #>> '{}', created_at
  FROM admin_marketing_new_user_gift_activity,
       LATERAL jsonb_path_query(payload, '$.** ? (@.type() == "string")') AS refs(value)
 WHERE value #>> '{}' ~ '(coupon_|TPL_|EXCHANGE|KCOIN_|PARK_TICKET|uat_)'
   AND value #>> '{}' !~ '^[0-9]{12,16}$'
UNION ALL
SELECT value #>> '{}', created_at
  FROM admin_marketing_new_user_gift_record,
       LATERAL jsonb_path_query(payload, '$.** ? (@.type() == "string")') AS refs(value)
 WHERE value #>> '{}' ~ '(coupon_|TPL_|EXCHANGE|KCOIN_|PARK_TICKET|uat_)'
   AND value #>> '{}' !~ '^[0-9]{12,16}$';

INSERT INTO hkp_coupon_template_no_cleanup_source (old_no, created_at)
SELECT third_party_coupon_id, created_at
  FROM admin_third_party_coupon_template
 WHERE COALESCE(third_party_coupon_id, '') <> ''
   AND third_party_coupon_id !~ '^[0-9]{12,16}$'
UNION ALL
SELECT third_party_coupon_id, created_at
  FROM admin_third_party_coupon_batch
 WHERE COALESCE(third_party_coupon_id, '') <> ''
   AND third_party_coupon_id !~ '^[0-9]{12,16}$'
UNION ALL
SELECT third_party_coupon_id, created_at
  FROM admin_third_party_coupon_code
 WHERE COALESCE(third_party_coupon_id, '') <> ''
   AND third_party_coupon_id !~ '^[0-9]{12,16}$'
UNION ALL
SELECT payload ->> 'thirdPartyCouponId', created_at
  FROM admin_third_party_coupon_template
 WHERE COALESCE(payload ->> 'thirdPartyCouponId', '') <> ''
   AND payload ->> 'thirdPartyCouponId' !~ '^[0-9]{12,16}$';

CREATE TEMP TABLE hkp_coupon_template_no_cleanup_map AS
WITH ranked AS (
    SELECT old_no,
           MIN(created_at) AS created_at,
           ROW_NUMBER() OVER (ORDER BY MIN(created_at), old_no) AS row_no
      FROM hkp_coupon_template_no_cleanup_source
     WHERE COALESCE(old_no, '') <> ''
     GROUP BY old_no
)
SELECT old_no,
       pg_temp.hkp_numeric_public_no('5', created_at, 5000000 + row_no) AS new_no
  FROM ranked;

ALTER TABLE hkp_coupon_template_no_cleanup_map
    ADD PRIMARY KEY (old_no);

CREATE UNIQUE INDEX idx_hkp_coupon_template_no_cleanup_new_no
    ON hkp_coupon_template_no_cleanup_map (new_no);

CREATE OR REPLACE FUNCTION pg_temp.hkp_replace_coupon_template_no(value TEXT)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    next_value TEXT := value;
    mapping RECORD;
BEGIN
    IF value IS NULL THEN
        RETURN NULL;
    END IF;
    FOR mapping IN
        SELECT old_no, new_no
          FROM hkp_coupon_template_no_cleanup_map
         ORDER BY length(old_no) DESC, old_no
    LOOP
        IF mapping.old_no ~ '^[0-9]+$' THEN
            next_value := replace(next_value, '"' || mapping.old_no || '"', '"' || mapping.new_no || '"');
        ELSE
            next_value := replace(next_value, mapping.old_no, mapping.new_no);
        END IF;
    END LOOP;
    RETURN next_value;
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.hkp_replace_coupon_template_no_jsonb(value JSONB)
RETURNS JSONB
LANGUAGE plpgsql
AS $$
DECLARE
    replaced TEXT;
BEGIN
    IF value IS NULL THEN
        RETURN value;
    END IF;
    replaced := pg_temp.hkp_replace_coupon_template_no(value::TEXT);
    RETURN replaced::JSONB;
END;
$$;

UPDATE admin_marketing_coupon_template target
   SET record_id = mapping.new_no,
       payload = pg_temp.hkp_replace_coupon_template_no_jsonb(target.payload),
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_template_no_cleanup_map mapping
 WHERE target.record_id = mapping.old_no;

UPDATE promotion_coupon_template target
   SET template_no = mapping.new_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_template_no_cleanup_map mapping
 WHERE target.template_no = mapping.old_no;

UPDATE promotion_member_coupon target
   SET template_no = mapping.new_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_template_no_cleanup_map mapping
 WHERE target.template_no = mapping.old_no;

UPDATE promotion_coupon_exchange_code target
   SET template_no = mapping.new_no,
       updated_at = CURRENT_TIMESTAMP
  FROM hkp_coupon_template_no_cleanup_map mapping
 WHERE target.template_no = mapping.old_no;

UPDATE crm_member_coupon_instance target
   SET template_no = mapping.new_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_template_no_cleanup_map mapping
 WHERE target.template_no = mapping.old_no;

UPDATE crm_coupon_issue_task target
   SET template_no = mapping.new_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_template_no_cleanup_map mapping
 WHERE target.template_no = mapping.old_no;

UPDATE crm_coupon_issue_recipient target
   SET template_no = mapping.new_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_template_no_cleanup_map mapping
 WHERE target.template_no = mapping.old_no;

UPDATE promotion_coupon_claim_operation target
   SET template_no = mapping.new_no,
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_template_no_cleanup_map mapping
 WHERE target.template_no = mapping.old_no;

UPDATE admin_third_party_coupon_template target
   SET third_party_coupon_id = mapping.new_no,
       payload = pg_temp.hkp_replace_coupon_template_no_jsonb(target.payload),
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_template_no_cleanup_map mapping
 WHERE target.third_party_coupon_id = mapping.old_no;

UPDATE admin_third_party_coupon_batch target
   SET third_party_coupon_id = mapping.new_no,
       payload = pg_temp.hkp_replace_coupon_template_no_jsonb(target.payload),
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_template_no_cleanup_map mapping
 WHERE target.third_party_coupon_id = mapping.old_no;

UPDATE admin_third_party_coupon_code target
   SET third_party_coupon_id = mapping.new_no,
       payload = pg_temp.hkp_replace_coupon_template_no_jsonb(target.payload),
       updated_at = CURRENT_TIMESTAMP,
       version = target.version + 1
  FROM hkp_coupon_template_no_cleanup_map mapping
 WHERE target.third_party_coupon_id = mapping.old_no;

UPDATE admin_third_party_coupon_upload_record
   SET submit_payload = pg_temp.hkp_replace_coupon_template_no_jsonb(submit_payload),
       updated_at = CURRENT_TIMESTAMP
 WHERE pg_temp.hkp_replace_coupon_template_no(submit_payload::TEXT) <> submit_payload::TEXT;

UPDATE admin_marketing_coupon_template
   SET payload = pg_temp.hkp_replace_coupon_template_no_jsonb(payload),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(payload::TEXT) <> payload::TEXT;

UPDATE admin_marketing_coupon_code
   SET payload = pg_temp.hkp_replace_coupon_template_no_jsonb(payload),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(payload::TEXT) <> payload::TEXT;

UPDATE admin_marketing_coupon_batch
   SET record_id = pg_temp.hkp_replace_coupon_template_no(record_id),
       title = pg_temp.hkp_replace_coupon_template_no(title),
       payload = pg_temp.hkp_replace_coupon_template_no_jsonb(payload),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(record_id) <> record_id
    OR pg_temp.hkp_replace_coupon_template_no(title) <> title
    OR pg_temp.hkp_replace_coupon_template_no(payload::TEXT) <> payload::TEXT;

UPDATE admin_marketing_claim_activity
   SET record_id = pg_temp.hkp_replace_coupon_template_no(record_id),
       payload = pg_temp.hkp_replace_coupon_template_no_jsonb(payload),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(record_id) <> record_id
    OR pg_temp.hkp_replace_coupon_template_no(payload::TEXT) <> payload::TEXT;

UPDATE admin_marketing_issue_task
   SET record_id = pg_temp.hkp_replace_coupon_template_no(record_id),
       payload = pg_temp.hkp_replace_coupon_template_no_jsonb(payload),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(record_id) <> record_id
    OR pg_temp.hkp_replace_coupon_template_no(payload::TEXT) <> payload::TEXT;

UPDATE admin_marketing_coupon_package
   SET payload = pg_temp.hkp_replace_coupon_template_no_jsonb(payload),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(payload::TEXT) <> payload::TEXT;

UPDATE admin_marketing_budget
   SET payload = pg_temp.hkp_replace_coupon_template_no_jsonb(payload),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(payload::TEXT) <> payload::TEXT;

UPDATE admin_marketing_mutex_scheme
   SET payload = pg_temp.hkp_replace_coupon_template_no_jsonb(payload),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(payload::TEXT) <> payload::TEXT;

UPDATE admin_marketing_new_user_gift_activity
   SET payload = pg_temp.hkp_replace_coupon_template_no_jsonb(payload),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(payload::TEXT) <> payload::TEXT;

UPDATE admin_marketing_new_user_gift_record
   SET payload = pg_temp.hkp_replace_coupon_template_no_jsonb(payload),
       updated_at = CURRENT_TIMESTAMP
 WHERE pg_temp.hkp_replace_coupon_template_no(payload::TEXT) <> payload::TEXT;

UPDATE crm_coupon_issue_task
   SET task_no = pg_temp.hkp_replace_coupon_template_no(task_no),
       extra_payload = pg_temp.hkp_replace_coupon_template_no_jsonb(extra_payload),
       source_snapshot = pg_temp.hkp_replace_coupon_template_no_jsonb(source_snapshot),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(task_no) <> task_no
    OR pg_temp.hkp_replace_coupon_template_no(extra_payload::TEXT) <> extra_payload::TEXT
    OR pg_temp.hkp_replace_coupon_template_no(source_snapshot::TEXT) <> source_snapshot::TEXT;

UPDATE crm_coupon_issue_recipient
   SET metadata = pg_temp.hkp_replace_coupon_template_no_jsonb(metadata),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(metadata::TEXT) <> metadata::TEXT;

UPDATE crm_coupon_issue_flow_log
   SET payload = pg_temp.hkp_replace_coupon_template_no_jsonb(payload)
 WHERE pg_temp.hkp_replace_coupon_template_no(payload::TEXT) <> payload::TEXT;

UPDATE crm_member_coupon_instance
   SET idempotency_key = pg_temp.hkp_replace_coupon_template_no(idempotency_key),
       extra_payload = pg_temp.hkp_replace_coupon_template_no_jsonb(extra_payload),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(idempotency_key) <> idempotency_key
    OR pg_temp.hkp_replace_coupon_template_no(extra_payload::TEXT) <> extra_payload::TEXT;

UPDATE promotion_coupon_claim_operation
   SET activity_id = pg_temp.hkp_replace_coupon_template_no(activity_id),
       idempotency_key = pg_temp.hkp_replace_coupon_template_no(idempotency_key),
       response_payload = pg_temp.hkp_replace_coupon_template_no_jsonb(response_payload),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(activity_id) <> activity_id
    OR pg_temp.hkp_replace_coupon_template_no(idempotency_key) <> idempotency_key
    OR pg_temp.hkp_replace_coupon_template_no(response_payload::TEXT) <> response_payload::TEXT;

UPDATE crm_member_benefit
   SET linked_coupon_template_ids = pg_temp.hkp_replace_coupon_template_no_jsonb(linked_coupon_template_ids),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(linked_coupon_template_ids::TEXT) <> linked_coupon_template_ids::TEXT;

UPDATE admin_mall_gift_rule
   SET coupon_template_ids = pg_temp.hkp_replace_coupon_template_no_jsonb(coupon_template_ids),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE pg_temp.hkp_replace_coupon_template_no(coupon_template_ids::TEXT) <> coupon_template_ids::TEXT;
