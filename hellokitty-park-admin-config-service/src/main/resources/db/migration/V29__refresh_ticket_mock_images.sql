-- Refresh UAT ticket mock images with real theme-park style static assets.

WITH ticket_mock_images(product_code, image_url, alt_text) AS (
    VALUES
        (
            'MENU_TICKET_FAMILY_2P1C',
            'https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_family.jpg',
            '亲子套票乐园入口示意'
        ),
        (
            'MENU_TICKET_CHILD_1DAY',
            'https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_child.jpg',
            '儿童票游乐设施示意'
        ),
        (
            'MENU_TICKET_ADULT_1DAY',
            'https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_adult.jpg',
            '成人票乐园摩天轮示意'
        )
)
UPDATE admin_ticket_product p
SET cover_images = jsonb_build_array(
        jsonb_build_object(
            'id', p.product_code || '_mock_20260610',
            'url', m.image_url,
            'alt', m.alt_text,
            'sortOrder', 1
        )
    ),
    audit_records = (
        SELECT COALESCE(jsonb_agg(record_item), '[]'::jsonb)
          FROM jsonb_array_elements(COALESCE(p.audit_records, '[]'::jsonb)) AS record_item
         WHERE record_item ->> 'id' <> 'TICKET_IMAGE_FIX_20260610'
    ) || jsonb_build_array(
        jsonb_build_object(
            'id', 'TICKET_IMAGE_FIX_20260610',
            'action', '修正票务图片',
            'operator', '实业部',
            'operatedAt', to_char(CURRENT_TIMESTAMP, 'YYYY-MM-DD HH24:MI'),
            'remark', '替换UAT票务中心旧mock图片，避免前端商品列表破图'
        )
    ),
    operator_name = '实业部',
    updated_by = 'system',
    updated_at = CURRENT_TIMESTAMP,
    version = p.version + 1
FROM ticket_mock_images m
WHERE p.product_code = m.product_code
  AND p.deleted = FALSE;
