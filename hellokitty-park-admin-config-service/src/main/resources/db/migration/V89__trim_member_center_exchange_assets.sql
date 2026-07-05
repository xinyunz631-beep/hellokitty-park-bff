WITH keep_items(item_no) AS (
    VALUES
        ('10201036917'),
        ('10201036918'),
        ('10201036921'),
        ('10201036922'),
        ('10301040080'),
        ('10302040114')
)
UPDATE crm_entry_config_item item
   SET deleted = TRUE,
       status = 'DISABLED',
       publish_status = 'draft',
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
 WHERE item.deleted = FALSE
   AND NOT EXISTS (
       SELECT 1
         FROM keep_items kept
        WHERE kept.item_no = item.item_no
   );

WITH keep_items(item_no) AS (
    VALUES
        ('10201036917'),
        ('10201036918'),
        ('10201036921'),
        ('10201036922'),
        ('10301040080'),
        ('10302040114')
),
payloads AS (
    SELECT item.item_no,
           COALESCE(NULLIF(item.extra_payload, ''), '{}')::jsonb AS payload
      FROM crm_entry_config_item item
      JOIN keep_items kept ON kept.item_no = item.item_no
)
UPDATE crm_entry_config_item item
   SET target_member_level_codes = '["L1","L2","L3"]'::jsonb,
       channels = '["miniProgram"]'::jsonb,
       fulfillment_type = 'voucher',
       tag_text = 'K币兑换',
       rule_items = jsonb_build_array(
           jsonb_build_object('ruleType', 'notice', 'title', 'sceneType', 'value', payloads.payload ->> 'sceneType'),
           jsonb_build_object('ruleType', 'notice', 'title', 'activityId', 'value', payloads.payload ->> 'activityId'),
           jsonb_build_object('ruleType', 'notice', 'title', 'buttonText', 'value', payloads.payload ->> 'buttonText'),
           jsonb_build_object('ruleType', 'notice', 'title', 'sourceName', 'value', payloads.payload ->> 'sourceName'),
           jsonb_build_object('ruleType', 'notice', 'title', 'activityName', 'value', payloads.payload ->> 'activityName'),
           jsonb_build_object('ruleType', 'notice', 'title', 'businessType', 'value', payloads.payload ->> 'businessType'),
           jsonb_build_object('ruleType', 'notice', 'title', 'dmsProductId', 'value', payloads.payload ->> 'dmsProductId'),
           jsonb_build_object('ruleType', 'notice', 'title', 'exchangeType', 'value', payloads.payload ->> 'exchangeType'),
           jsonb_build_object('ruleType', 'notice', 'title', 'dmsCategoryId', 'value', payloads.payload ->> 'dmsCategoryId')
       ),
       deleted = FALSE,
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP,
       version = version + 1
  FROM payloads
 WHERE item.item_no = payloads.item_no;
