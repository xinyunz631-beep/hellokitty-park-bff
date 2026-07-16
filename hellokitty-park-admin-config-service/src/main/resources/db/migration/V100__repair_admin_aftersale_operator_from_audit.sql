WITH placeholder_aftersales AS (
    SELECT a.id,
           a.record_id,
           a.updated_at
      FROM admin_order_aftersale a
     WHERE a.deleted = FALSE
       AND a.aftersale_status IN ('approved', 'rejected', 'completed')
       AND (
           a.operator_name IN ('当前用户', 'mini-program')
           OR a.created_by = '当前用户'
           OR a.payload ->> 'operator' IN ('当前用户', 'mini-program')
           OR a.payload ->> 'processor' IN ('当前用户', 'mini-program')
           OR EXISTS (
               SELECT 1
                 FROM jsonb_array_elements(
                          CASE
                              WHEN jsonb_typeof(a.payload -> 'progress') = 'array'
                                  THEN a.payload -> 'progress'
                              ELSE '[]'::jsonb
                          END
                      ) progress_item
                WHERE progress_item ->> 'operator' IN ('当前用户', 'mini-program')
           )
       )
), audit_candidates AS (
    SELECT a.id,
           l.operator_account_no || '/' || l.operator_username AS operator_name,
           COUNT(*) OVER (PARTITION BY a.id) AS candidate_count,
           ROW_NUMBER() OVER (
               PARTITION BY a.id
               ORDER BY ABS(EXTRACT(EPOCH FROM (l.occurred_at - a.updated_at))), l.id DESC
           ) AS candidate_rank
      FROM placeholder_aftersales a
      JOIN admin_access_operation_audit_log l
        ON l.success = TRUE
       AND l.request_method = 'PATCH'
       AND l.request_path = '/api/admin-config/orders/aftersales/' || a.record_id || '/audit'
       AND l.occurred_at BETWEEN a.updated_at - INTERVAL '10 minutes'
                             AND a.updated_at + INTERVAL '10 minutes'
     WHERE l.operator_account_no IS NOT NULL
       AND l.operator_username IS NOT NULL
), matched_aftersales AS (
    SELECT id,
           operator_name
      FROM audit_candidates
     WHERE candidate_count = 1
       AND candidate_rank = 1
), repaired_payloads AS (
    SELECT a.id,
           m.operator_name,
           jsonb_set(
               jsonb_set(
                   jsonb_set(
                       jsonb_set(a.payload, '{operator}', to_jsonb(m.operator_name), TRUE),
                       '{processor}',
                       to_jsonb(m.operator_name),
                       TRUE
                   ),
                   '{reviewedBy}',
                   to_jsonb(m.operator_name),
                   TRUE
               ),
               '{progress}',
               CASE
                   WHEN jsonb_typeof(a.payload -> 'progress') = 'array' THEN COALESCE(
                       (
                           SELECT jsonb_agg(
                                      CASE
                                          WHEN progress_item.value ->> 'operator' IN ('当前用户', 'mini-program')
                                           AND progress_item.value ->> 'action' IN ('审核通过', '驳回申请', '处理完成', '更新进度')
                                              THEN jsonb_set(
                                                       progress_item.value,
                                                       '{operator}',
                                                       to_jsonb(m.operator_name),
                                                       TRUE
                                                   )
                                          ELSE progress_item.value
                                      END
                                      ORDER BY progress_item.ordinality
                                  )
                             FROM jsonb_array_elements(a.payload -> 'progress')
                                  WITH ORDINALITY AS progress_item(value, ordinality)
                       ),
                       '[]'::jsonb
                   )
                   ELSE COALESCE(a.payload -> 'progress', '[]'::jsonb)
               END,
               TRUE
           ) AS payload
      FROM admin_order_aftersale a
      JOIN matched_aftersales m ON m.id = a.id
)
UPDATE admin_order_aftersale a
   SET operator_name = repaired.operator_name,
       payload = repaired.payload,
       created_by = CASE
           WHEN a.created_by = '当前用户' THEN repaired.operator_name
           ELSE a.created_by
       END,
       updated_by = repaired.operator_name,
       version = a.version + 1
  FROM repaired_payloads repaired
 WHERE a.id = repaired.id;
