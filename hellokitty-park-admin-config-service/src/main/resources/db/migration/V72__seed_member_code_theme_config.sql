INSERT INTO admin_mini_program_ad_page (
    page_no, page_code, page_name, field_config, sort_order, status, description, created_by, updated_by
) VALUES (
    'MP_PAGE_member_code',
    'member_code',
    '会员码',
    '{"enabledFields":["backgroundImage","materialImage"],"imageRules":{"backgroundImage":{"showName":"页面背景图","width":1125,"height":759,"maxSizeKb":800,"required":false},"materialImage":{"showName":"顶部头图","width":760,"height":430,"maxSizeKb":800,"required":false}}}'::jsonb,
    65,
    'ENABLED',
    '小程序会员码页面主题图配置',
    '系统管理员',
    '系统管理员'
)
ON CONFLICT (page_code) DO UPDATE SET
    page_name = EXCLUDED.page_name,
    field_config = EXCLUDED.field_config,
    sort_order = EXCLUDED.sort_order,
    status = EXCLUDED.status,
    description = EXCLUDED.description,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_mini_program_ad_page.version + 1;

INSERT INTO admin_mini_program_ad_slot (
    slot_no, page_code, slot_code, slot_name, field_config, sort_order, status, description, created_by, updated_by
) VALUES
(
    'MP_SLOT_member_code_background',
    'member_code',
    'member_code_background',
    '会员码背景图',
    '{"enabledFields":["backgroundImage"],"imageRules":{"backgroundImage":{"showName":"页面背景图","width":1125,"height":759,"maxSizeKb":800,"required":false}}}'::jsonb,
    100,
    'ENABLED',
    '会员码页面底图，覆盖整页背景',
    '系统管理员',
    '系统管理员'
),
(
    'MP_SLOT_member_code_logo',
    'member_code',
    'member_code_logo',
    '会员码顶部头图',
    '{"enabledFields":["materialImage"],"imageRules":{"materialImage":{"showName":"顶部头图","width":760,"height":430,"maxSizeKb":800,"required":false}}}'::jsonb,
    90,
    'ENABLED',
    '会员码卡片上方 Hello Kitty Park 头图',
    '系统管理员',
    '系统管理员'
)
ON CONFLICT (page_code, slot_code) DO UPDATE SET
    slot_name = EXCLUDED.slot_name,
    field_config = EXCLUDED.field_config,
    sort_order = EXCLUDED.sort_order,
    status = EXCLUDED.status,
    description = EXCLUDED.description,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_mini_program_ad_slot.version + 1;

INSERT INTO admin_mini_program_ad (
    ad_no, page_code, slot_code, title, subtitle, content, rich_text,
    image_url, mobile_image_url, jump_type, jump_target, jump_mini_program_app_id,
    sort_order, status, effective_at, expired_at, description, created_by, updated_by
) VALUES
(
    'MP_AD_member_code_background_default',
    'member_code',
    'member_code_background',
    '会员码背景图',
    NULL,
    NULL,
    NULL,
    'https://image.hellokittypark.cn/10000_kitty_theme_2ab24dff-c907-45bb-a3e3-7902b1227530.png',
    'https://image.hellokittypark.cn/10000_kitty_theme_2ab24dff-c907-45bb-a3e3-7902b1227530.png',
    'custom',
    NULL,
    NULL,
    100,
    'ENABLED',
    CURRENT_TIMESTAMP - INTERVAL '1 day',
    NULL,
    '会员码页面默认背景图',
    '系统管理员',
    '系统管理员'
),
(
    'MP_AD_member_code_logo_default',
    'member_code',
    'member_code_logo',
    '会员码顶部头图',
    NULL,
    NULL,
    NULL,
    'https://hellokitty-uat.yoursite.xin/ng/member-code/theme-logo-20260629.png',
    'https://hellokitty-uat.yoursite.xin/ng/member-code/theme-logo-20260629.png',
    'custom',
    NULL,
    NULL,
    100,
    'ENABLED',
    CURRENT_TIMESTAMP - INTERVAL '1 day',
    NULL,
    '会员码页面默认 Hello Kitty Park 头图',
    '系统管理员',
    '系统管理员'
)
ON CONFLICT (ad_no) DO UPDATE SET
    page_code = EXCLUDED.page_code,
    slot_code = EXCLUDED.slot_code,
    title = EXCLUDED.title,
    subtitle = EXCLUDED.subtitle,
    content = EXCLUDED.content,
    rich_text = EXCLUDED.rich_text,
    image_url = EXCLUDED.image_url,
    mobile_image_url = EXCLUDED.mobile_image_url,
    jump_type = EXCLUDED.jump_type,
    jump_target = EXCLUDED.jump_target,
    jump_mini_program_app_id = EXCLUDED.jump_mini_program_app_id,
    sort_order = EXCLUDED.sort_order,
    status = EXCLUDED.status,
    effective_at = EXCLUDED.effective_at,
    expired_at = EXCLUDED.expired_at,
    description = EXCLUDED.description,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_mini_program_ad.version + 1;
