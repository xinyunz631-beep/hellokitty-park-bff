-- 暑期套票副标题去掉「短信」：小程序已展示入园凭证，不再走短信交付文案。

UPDATE admin_ticket_product
SET subtitle = '成人×2,儿童×1，双日凭证',
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE product_code = 'HKP-PKG-SUMMER-FAM-2D'
  AND deleted = FALSE
  AND subtitle = '成人×2,儿童×1，双日短信凭证';

UPDATE admin_ticket_product
SET subtitle = '成人×1,儿童×1，双日凭证',
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE product_code = 'HKP-PKG-SUMMER-PC-2D'
  AND deleted = FALSE
  AND subtitle = '成人×1,儿童×1，双日短信凭证';

UPDATE admin_ticket_product
SET usage_instruction_html = REPLACE(
        REPLACE(usage_instruction_html, '短信凭证交付', '小程序凭证交付'),
        '按短信凭证入园，小程序不展示二维码',
        '按小程序入园凭证入园'
    ),
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE product_code IN ('HKP-PKG-SUMMER-FAM-2D', 'HKP-PKG-SUMMER-PC-2D')
  AND deleted = FALSE
  AND usage_instruction_html IS NOT NULL
  AND (
      usage_instruction_html LIKE '%短信凭证%'
  );

UPDATE admin_ticket_product
SET notice = REPLACE(notice, '按短信凭证入园，小程序不展示二维码', '按小程序入园凭证入园'),
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE product_code IN ('HKP-PKG-SUMMER-FAM-2D', 'HKP-PKG-SUMMER-PC-2D')
  AND deleted = FALSE
  AND notice LIKE '%短信凭证%';
