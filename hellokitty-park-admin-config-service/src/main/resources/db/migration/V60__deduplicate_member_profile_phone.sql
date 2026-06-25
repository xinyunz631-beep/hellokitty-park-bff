-- Deduplicate active CRM members by phone before enforcing one active member per phone.
-- Assets and operational records are moved to the selected survivor; duplicate profiles are soft-deleted.

UPDATE crm_member_profile
   SET phone_country_code = COALESCE(NULLIF(phone_country_code, ''), '86'),
       phone = NULLIF(regexp_replace(COALESCE(phone, ''), '[^0-9]', '', 'g'), ''),
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE deleted = FALSE
   AND (
       phone_country_code IS NULL
       OR phone_country_code = ''
       OR phone IS DISTINCT FROM NULLIF(regexp_replace(COALESCE(phone, ''), '[^0-9]', '', 'g'), '')
   );

CREATE TABLE IF NOT EXISTS crm_member_phone_dedup_audit (
    id BIGSERIAL PRIMARY KEY,
    phone_country_code VARCHAR(8) NOT NULL,
    phone VARCHAR(32) NOT NULL,
    survivor_member_no VARCHAR(64) NOT NULL,
    duplicate_member_no VARCHAR(64) NOT NULL UNIQUE,
    survivor_profile JSONB NOT NULL DEFAULT '{}'::jsonb,
    duplicate_profile JSONB NOT NULL DEFAULT '{}'::jsonb,
    survivor_asset_score BIGINT NOT NULL DEFAULT 0,
    duplicate_asset_score BIGINT NOT NULL DEFAULT 0,
    merge_reason VARCHAR(128) NOT NULL DEFAULT 'phone_duplicate',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE crm_member_phone_dedup_audit IS 'CRM 会员手机号去重审计表，记录被软删会员合并到保留会员的映射';
COMMENT ON COLUMN crm_member_phone_dedup_audit.survivor_member_no IS '手机号重复组中保留的会员编号';
COMMENT ON COLUMN crm_member_phone_dedup_audit.duplicate_member_no IS '手机号重复组中被合并并软删除的会员编号';

WITH active_profile AS (
    SELECT p.*,
           COALESCE(NULLIF(p.phone_country_code, ''), '86') AS normalized_country_code,
           NULLIF(regexp_replace(COALESCE(p.phone, ''), '[^0-9]', '', 'g'), '') AS normalized_phone
      FROM crm_member_profile p
     WHERE p.deleted = FALSE
),
duplicate_phone AS (
    SELECT normalized_country_code, normalized_phone
      FROM active_profile
     WHERE normalized_phone IS NOT NULL
     GROUP BY normalized_country_code, normalized_phone
    HAVING COUNT(*) > 1
),
crm_coupon AS (
    SELECT member_no, COUNT(*) AS coupon_count
      FROM crm_member_coupon_instance
     WHERE deleted = FALSE
     GROUP BY member_no
),
promotion_coupon AS (
    SELECT user_id, COUNT(*) AS coupon_count
      FROM promotion_member_coupon
     GROUP BY user_id
),
order_asset AS (
    SELECT user_id, COUNT(*) AS order_count
      FROM park_order
     WHERE deleted = FALSE
     GROUP BY user_id
),
annual_card AS (
    SELECT member_no, COUNT(*) AS card_count
      FROM member_annual_card
     WHERE deleted = FALSE
       AND member_no IS NOT NULL
     GROUP BY member_no
),
scored AS (
    SELECT p.id,
           p.member_no,
           p.normalized_country_code,
           p.normalized_phone,
           to_jsonb(p) AS profile_snapshot,
           (
               COALESCE(p.points_balance, 0)
               + COALESCE(p.pending_points, 0)
               + COALESCE(p.expiring_points, 0)
               + COALESCE(p.growth_value, 0)
               + COALESCE(p.card_balance_cent, 0) / 100
               + COALESCE(p.principal_balance_cent, 0) / 100
               + COALESCE(p.gift_balance_cent, 0) / 100
               + COALESCE(p.frozen_balance_cent, 0) / 100
               + COALESCE(cc.coupon_count, 0) * 1000000
               + COALESCE(pc.coupon_count, 0) * 1000000
               + COALESCE(oa.order_count, 0) * 10000
               + COALESCE(ac.card_count, 0) * 1000000
           ) AS asset_score,
           ROW_NUMBER() OVER (
               PARTITION BY p.normalized_country_code, p.normalized_phone
               ORDER BY
                   (
                       COALESCE(p.points_balance, 0)
                       + COALESCE(p.pending_points, 0)
                       + COALESCE(p.expiring_points, 0)
                       + COALESCE(p.growth_value, 0)
                       + COALESCE(p.card_balance_cent, 0) / 100
                       + COALESCE(p.principal_balance_cent, 0) / 100
                       + COALESCE(p.gift_balance_cent, 0) / 100
                       + COALESCE(p.frozen_balance_cent, 0) / 100
                       + COALESCE(cc.coupon_count, 0) * 1000000
                       + COALESCE(pc.coupon_count, 0) * 1000000
                       + COALESCE(oa.order_count, 0) * 10000
                       + COALESCE(ac.card_count, 0) * 1000000
                   ) DESC,
                   CASE WHEN p.member_no LIKE 'LEGACY_%' THEN 0 ELSE 1 END DESC,
                   p.updated_at DESC,
                   p.created_at DESC,
                   p.id ASC
           ) AS survivor_rank
      FROM active_profile p
      JOIN duplicate_phone d
        ON d.normalized_country_code = p.normalized_country_code
       AND d.normalized_phone = p.normalized_phone
      LEFT JOIN crm_coupon cc ON cc.member_no = p.member_no
      LEFT JOIN promotion_coupon pc ON pc.user_id = p.member_no
      LEFT JOIN order_asset oa ON oa.user_id = p.member_no
      LEFT JOIN annual_card ac ON ac.member_no = p.member_no
),
survivor AS (
    SELECT *
      FROM scored
     WHERE survivor_rank = 1
),
duplicate AS (
    SELECT *
      FROM scored
     WHERE survivor_rank > 1
)
INSERT INTO crm_member_phone_dedup_audit (
    phone_country_code,
    phone,
    survivor_member_no,
    duplicate_member_no,
    survivor_profile,
    duplicate_profile,
    survivor_asset_score,
    duplicate_asset_score
)
SELECT d.normalized_country_code,
       d.normalized_phone,
       s.member_no,
       d.member_no,
       s.profile_snapshot,
       d.profile_snapshot,
       s.asset_score,
       d.asset_score
  FROM duplicate d
  JOIN survivor s
    ON s.normalized_country_code = d.normalized_country_code
   AND s.normalized_phone = d.normalized_phone
ON CONFLICT (duplicate_member_no) DO NOTHING;

WITH duplicate_balance AS (
    SELECT a.survivor_member_no,
           SUM(COALESCE(d.points_balance, 0)) AS points_balance,
           SUM(COALESCE(d.pending_points, 0)) AS pending_points,
           SUM(COALESCE(d.expiring_points, 0)) AS expiring_points,
           MAX(d.points_expire_at) AS points_expire_at,
           SUM(COALESCE(d.growth_value, 0)) AS growth_value,
           SUM(COALESCE(d.order_count, 0)) AS order_count,
           SUM(COALESCE(d.paid_amount_cent, 0)) AS paid_amount_cent,
           SUM(COALESCE(d.card_balance_cent, 0)) AS card_balance_cent,
           SUM(COALESCE(d.principal_balance_cent, 0)) AS principal_balance_cent,
           SUM(COALESCE(d.gift_balance_cent, 0)) AS gift_balance_cent,
           SUM(COALESCE(d.frozen_balance_cent, 0)) AS frozen_balance_cent
      FROM crm_member_phone_dedup_audit a
      JOIN crm_member_profile d ON d.member_no = a.duplicate_member_no
     WHERE d.deleted = FALSE
     GROUP BY a.survivor_member_no
)
UPDATE crm_member_profile s
   SET points_balance = COALESCE(s.points_balance, 0) + duplicate_balance.points_balance,
       pending_points = COALESCE(s.pending_points, 0) + duplicate_balance.pending_points,
       expiring_points = COALESCE(s.expiring_points, 0) + duplicate_balance.expiring_points,
       points_expire_at = CASE
           WHEN s.points_expire_at IS NULL THEN duplicate_balance.points_expire_at
           WHEN duplicate_balance.points_expire_at IS NULL THEN s.points_expire_at
           ELSE GREATEST(s.points_expire_at, duplicate_balance.points_expire_at)
       END,
       growth_value = COALESCE(s.growth_value, 0) + duplicate_balance.growth_value,
       order_count = COALESCE(s.order_count, 0) + duplicate_balance.order_count,
       paid_amount_cent = COALESCE(s.paid_amount_cent, 0) + duplicate_balance.paid_amount_cent,
       card_balance_cent = COALESCE(s.card_balance_cent, 0) + duplicate_balance.card_balance_cent,
       principal_balance_cent = COALESCE(s.principal_balance_cent, 0) + duplicate_balance.principal_balance_cent,
       gift_balance_cent = COALESCE(s.gift_balance_cent, 0) + duplicate_balance.gift_balance_cent,
       frozen_balance_cent = COALESCE(s.frozen_balance_cent, 0) + duplicate_balance.frozen_balance_cent,
       updated_at = CURRENT_TIMESTAMP,
       version = s.version + 1
  FROM duplicate_balance
 WHERE s.member_no = duplicate_balance.survivor_member_no;

INSERT INTO crm_member_stat (member_no, favorite_count, coupon_count, distribution_amount_cent, created_at, updated_at, version)
SELECT a.survivor_member_no,
       SUM(COALESCE(s.favorite_count, 0)),
       SUM(COALESCE(s.coupon_count, 0)),
       SUM(COALESCE(s.distribution_amount_cent, 0)),
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP,
       0
  FROM crm_member_phone_dedup_audit a
  JOIN crm_member_stat s ON s.member_no = a.duplicate_member_no
 GROUP BY a.survivor_member_no
ON CONFLICT (member_no) DO UPDATE
   SET favorite_count = crm_member_stat.favorite_count + EXCLUDED.favorite_count,
       coupon_count = crm_member_stat.coupon_count + EXCLUDED.coupon_count,
       distribution_amount_cent = crm_member_stat.distribution_amount_cent + EXCLUDED.distribution_amount_cent,
       updated_at = CURRENT_TIMESTAMP,
       version = crm_member_stat.version + 1;

DELETE FROM crm_member_stat s
 USING crm_member_phone_dedup_audit a
 WHERE s.member_no = a.duplicate_member_no;

UPDATE admin_member_profile_operation_log t
   SET member_no = a.survivor_member_no
  FROM crm_member_phone_dedup_audit a
 WHERE t.member_no = a.duplicate_member_no;

UPDATE admin_member_growth_record t
   SET member_no = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.member_no = a.duplicate_member_no;

UPDATE admin_member_code_writeoff t
   SET member_no = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.member_no = a.duplicate_member_no;

UPDATE crm_member_address t
   SET member_no = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.member_no = a.duplicate_member_no;

UPDATE crm_member_coupon_instance t
   SET member_no = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.member_no = a.duplicate_member_no;

UPDATE crm_coupon_issue_recipient t
   SET member_no = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.member_no = a.duplicate_member_no;

UPDATE admin_ticket_instance t
   SET member_no = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.member_no = a.duplicate_member_no;

UPDATE admin_marketing_new_user_gift_record t
   SET member_no = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.member_no = a.duplicate_member_no;

UPDATE member_annual_card t
   SET member_no = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.member_no = a.duplicate_member_no;

UPDATE member_annual_card t
   SET user_id = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.user_id = a.duplicate_member_no;

UPDATE park_order t
   SET user_id = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.user_id = a.duplicate_member_no;

UPDATE promotion_member_coupon t
   SET user_id = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.user_id = a.duplicate_member_no;

UPDATE promotion_snapshot t
   SET user_id = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.user_id = a.duplicate_member_no;

UPDATE promotion_budget_log t
   SET user_id = a.survivor_member_no
  FROM crm_member_phone_dedup_audit a
 WHERE t.user_id = a.duplicate_member_no;

UPDATE promotion_refund_return_operation t
   SET user_id = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP
  FROM crm_member_phone_dedup_audit a
 WHERE t.user_id = a.duplicate_member_no
   AND NOT EXISTS (
       SELECT 1
         FROM promotion_refund_return_operation existing
        WHERE existing.user_id = a.survivor_member_no
          AND existing.idempotency_key = t.idempotency_key
   );

UPDATE crm_member_favorite_product t
   SET member_no = a.survivor_member_no,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.member_no = a.duplicate_member_no
   AND NOT EXISTS (
       SELECT 1
         FROM crm_member_favorite_product existing
        WHERE existing.member_no = a.survivor_member_no
          AND existing.product_id = t.product_id
   );

UPDATE crm_legacy_member_bind t
   SET member_no = a.survivor_member_no,
       phone = a.phone,
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.member_no = a.duplicate_member_no
   AND NOT EXISTS (
       SELECT 1
         FROM crm_legacy_member_bind existing
        WHERE existing.member_no = a.survivor_member_no
   );

UPDATE crm_legacy_member_bind t
   SET bind_status = 'UNBOUND',
       updated_at = CURRENT_TIMESTAMP,
       version = t.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE t.member_no = a.duplicate_member_no
   AND t.bind_status = 'BOUND';

UPDATE crm_member_profile d
   SET deleted = TRUE,
       status = 'DISABLED',
       phone = NULL,
       remark = LEFT(CONCAT_WS('；', NULLIF(d.remark, ''), '手机号重复，已合并到 ' || a.survivor_member_no), 512),
       updated_at = CURRENT_TIMESTAMP,
       version = d.version + 1
  FROM crm_member_phone_dedup_audit a
 WHERE d.member_no = a.duplicate_member_no
   AND d.deleted = FALSE;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
          FROM crm_member_profile
         WHERE deleted = FALSE
           AND phone IS NOT NULL
           AND phone <> ''
         GROUP BY phone_country_code, phone
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION 'crm_member_profile still has duplicate active phones';
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_member_profile_active_phone
    ON crm_member_profile (phone_country_code, phone)
    WHERE phone IS NOT NULL AND phone <> '' AND deleted = FALSE;
