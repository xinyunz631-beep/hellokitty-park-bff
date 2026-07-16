-- 乐园导览：从 CMS parkGuide 迁到小程序广告位 park_guide（小程序仍调原 park-guide 接口，后端兼容读取）。
INSERT INTO admin_mini_program_ad_page (
    page_no, page_code, page_name, field_config, sort_order, status, description, created_by, updated_by
) VALUES (
    'MP_PAGE_park_guide',
    'park_guide',
    '乐园导览',
    '{"enabledFields":["title","subtitle","backgroundImage","materialImage","jumpConfig"],"imageRules":{"backgroundImage":{"showName":"导览图","width":1200,"height":800,"maxSizeKb":2048,"required":false},"materialImage":{"showName":"分区图","width":520,"height":360,"maxSizeKb":600,"required":false}}}'::jsonb,
    70,
    'ENABLED',
    '乐园导览页广告配置，供 /api/bff/content/mini-program/park-guide 读取',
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
) VALUES (
    'MP_SLOT_park_guide',
    'park_guide',
    'park_guide',
    '乐园导览',
    '{"enabledFields":["title","subtitle","backgroundImage","materialImage","jumpConfig"],"imageRules":{"backgroundImage":{"showName":"导览图","width":1200,"height":800,"maxSizeKb":2048,"required":false},"materialImage":{"showName":"分区图","width":520,"height":360,"maxSizeKb":600,"required":false}}}'::jsonb,
    100,
    'ENABLED',
    '导览地图用广告名称/标题含「导览地图」或 content.placement=导览地图；其余为服务分区',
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
    ad_no, page_code, slot_code, ad_name, title, subtitle, content, rich_text,
    image_url, mobile_image_url, background_image, material_image, icon_image,
    jump_type, jump_target, jump_mini_program_app_id,
    sort_order, status, effective_at, expired_at, description, created_by, updated_by
) VALUES (
    'MP_AD_park_guide_map',
    'park_guide',
    'park_guide',
    '导览地图',
    '乐园导览',
    '查看园区地图和服务分区',
    '{"placement":"导览地图","targetType":"parkGuideArea","targetValue":"area_full_map","mapAreaCode":"area_full_map"}',
    NULL,
    'https://ty.hellokittypark.cn/ng/2026/07/17/c525328a0eeb47a7b5d61f9bc9103368.jpg',
    'https://ty.hellokittypark.cn/ng/2026/07/17/c525328a0eeb47a7b5d61f9bc9103368.jpg',
    'https://ty.hellokittypark.cn/ng/2026/07/17/c525328a0eeb47a7b5d61f9bc9103368.jpg',
    NULL,
    NULL,
    'custom',
    NULL,
    NULL,
    1,
    'ENABLED',
    CURRENT_TIMESTAMP - INTERVAL '1 day',
    NULL,
    '由 CMS parkGuide 导览地图迁移而来',
    '系统管理员',
    '系统管理员'
)
ON CONFLICT (ad_no) DO UPDATE SET
    page_code = EXCLUDED.page_code,
    slot_code = EXCLUDED.slot_code,
    ad_name = EXCLUDED.ad_name,
    title = EXCLUDED.title,
    subtitle = EXCLUDED.subtitle,
    content = EXCLUDED.content,
    image_url = EXCLUDED.image_url,
    mobile_image_url = EXCLUDED.mobile_image_url,
    background_image = EXCLUDED.background_image,
    sort_order = EXCLUDED.sort_order,
    status = EXCLUDED.status,
    effective_at = COALESCE(admin_mini_program_ad.effective_at, EXCLUDED.effective_at),
    description = EXCLUDED.description,
    updated_by = EXCLUDED.updated_by,
    updated_at = CURRENT_TIMESTAMP,
    deleted = FALSE,
    version = admin_mini_program_ad.version + 1;
