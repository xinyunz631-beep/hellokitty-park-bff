ALTER TABLE admin_access_operation_audit_log
    ALTER COLUMN operator_display_name TYPE VARCHAR(160);

ALTER TABLE admin_system_config
    ALTER COLUMN operator_name TYPE VARCHAR(160),
    ALTER COLUMN created_by TYPE VARCHAR(160),
    ALTER COLUMN updated_by TYPE VARCHAR(160);

ALTER TABLE admin_constant_group
    ALTER COLUMN operator_name TYPE VARCHAR(160),
    ALTER COLUMN created_by TYPE VARCHAR(160),
    ALTER COLUMN updated_by TYPE VARCHAR(160);

ALTER TABLE admin_constant_item
    ALTER COLUMN operator_name TYPE VARCHAR(160),
    ALTER COLUMN created_by TYPE VARCHAR(160),
    ALTER COLUMN updated_by TYPE VARCHAR(160);

ALTER TABLE admin_export_center_task
    ALTER COLUMN operator_name TYPE VARCHAR(160),
    ALTER COLUMN created_by TYPE VARCHAR(160),
    ALTER COLUMN updated_by TYPE VARCHAR(160);

ALTER TABLE admin_ticket_instance
    ALTER COLUMN created_by TYPE VARCHAR(160),
    ALTER COLUMN updated_by TYPE VARCHAR(160);

ALTER TABLE admin_ticket_instance_operation_log
    ALTER COLUMN operator_name TYPE VARCHAR(160);

ALTER TABLE member_annual_card
    ALTER COLUMN activated_by TYPE VARCHAR(160),
    ALTER COLUMN created_by TYPE VARCHAR(160),
    ALTER COLUMN updated_by TYPE VARCHAR(160);

UPDATE admin_access_operation_audit_log
   SET operator_display_name = operator_account_no || '/' || operator_username
 WHERE operator_account_no IS NOT NULL
   AND operator_username IS NOT NULL
   AND operator_display_name IS DISTINCT FROM operator_account_no || '/' || operator_username;

WITH matched_annual_card_activation AS (
    SELECT DISTINCT ON (a.id)
           a.id,
           l.operator_account_no || '/' || l.operator_username AS operator_name
      FROM member_annual_card a
      JOIN admin_access_operation_audit_log l
        ON l.request_method = 'POST'
       AND l.success = TRUE
       AND l.operator_account_no IS NOT NULL
       AND l.operator_username IS NOT NULL
       AND l.request_path IN (
               '/api/admin-config/ticket/annual-cards/' || a.card_id || '/activate',
               '/api/admin-config/ticket/annual-cards/' || a.card_no || '/activate'
           )
       AND l.occurred_at BETWEEN a.activated_at - INTERVAL '10 minutes'
                             AND a.activated_at + INTERVAL '10 minutes'
     WHERE a.deleted = FALSE
       AND a.status = 'ACTIVE'
       AND a.activated_at IS NOT NULL
       AND (
           a.activated_by = 'system'
           OR a.updated_by = 'system'
           OR a.activation_logs @> '[{"action":"activate","operator":"system"}]'::jsonb
           OR a.status_logs @> '[{"toStatus":"ACTIVE","operator":"system"}]'::jsonb
       )
     ORDER BY a.id, ABS(EXTRACT(EPOCH FROM (l.occurred_at - a.activated_at)))
)
UPDATE member_annual_card a
   SET activated_by = CASE WHEN a.activated_by = 'system' THEN m.operator_name ELSE a.activated_by END,
       updated_by = CASE WHEN a.updated_by = 'system' THEN m.operator_name ELSE a.updated_by END,
       activation_logs = COALESCE(
           (
               SELECT jsonb_agg(
                          CASE
                              WHEN item.value ->> 'action' = 'activate'
                               AND item.value ->> 'operator' = 'system'
                                  THEN jsonb_set(item.value, '{operator}', to_jsonb(m.operator_name), TRUE)
                              ELSE item.value
                          END
                          ORDER BY item.ordinality
                      )
                 FROM jsonb_array_elements(COALESCE(a.activation_logs, '[]'::jsonb)) WITH ORDINALITY AS item(value, ordinality)
           ),
           '[]'::jsonb
       ),
       status_logs = COALESCE(
           (
               SELECT jsonb_agg(
                          CASE
                              WHEN item.value ->> 'toStatus' = 'ACTIVE'
                               AND item.value ->> 'operator' = 'system'
                                  THEN jsonb_set(item.value, '{operator}', to_jsonb(m.operator_name), TRUE)
                              ELSE item.value
                          END
                          ORDER BY item.ordinality
                      )
                 FROM jsonb_array_elements(COALESCE(a.status_logs, '[]'::jsonb)) WITH ORDINALITY AS item(value, ordinality)
           ),
           '[]'::jsonb
       ),
       updated_at = CURRENT_TIMESTAMP,
       version = a.version + 1
  FROM matched_annual_card_activation m
 WHERE a.id = m.id;
