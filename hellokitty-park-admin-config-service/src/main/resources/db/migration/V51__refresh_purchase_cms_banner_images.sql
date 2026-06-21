UPDATE admin_cms_resource_slot
SET image_url = 'https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_family.jpg',
    mobile_image_url = 'https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_family.jpg',
    updated_by = 'system',
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE scene_type = 'TICKET'
  AND page_code = 'PURCHASE_HOME'
  AND slot_code = 'PURCHASE_BANNER_01'
  AND deleted = FALSE;

UPDATE admin_cms_resource_slot
SET image_url = 'https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_child.jpg',
    mobile_image_url = 'https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_child.jpg',
    updated_by = 'system',
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE scene_type = 'TICKET'
  AND page_code = 'PURCHASE_HOME'
  AND slot_code = 'PURCHASE_BANNER_02'
  AND deleted = FALSE;

UPDATE admin_cms_resource_slot
SET image_url = 'https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_adult.jpg',
    mobile_image_url = 'https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_adult.jpg',
    updated_by = 'system',
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE scene_type = 'TICKET'
  AND page_code = 'PURCHASE_HOME'
  AND slot_code = 'PURCHASE_BANNER_03'
  AND deleted = FALSE;
