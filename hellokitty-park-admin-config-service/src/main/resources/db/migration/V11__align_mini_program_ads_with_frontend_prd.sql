ALTER TABLE admin_mini_program_ad_slot
    ADD COLUMN IF NOT EXISTS field_config JSONB NOT NULL DEFAULT '{"enabledFields":["title","backgroundImage","jumpConfig"],"imageRules":{"backgroundImage":{"showName":"背景图","width":750,"height":320,"maxSizeKb":600,"required":false}}}'::jsonb;

COMMENT ON COLUMN admin_mini_program_ad_slot.field_config IS '资源位字段配置 JSON，包含 enabledFields 和 imageRules';

INSERT INTO admin_mini_program_ad_page (
    page_no, page_code, page_name, field_config, sort_order, status, description, created_by, updated_by
) VALUES
('MP_PAGE_index', 'index', '首页', '{"enabledFields":["title","subtitle","backgroundImage","materialImage","iconImage","jumpConfig","richTextHtml"],"imageRules":{"backgroundImage":{"showName":"背景图","width":750,"height":320,"maxSizeKb":600,"required":false},"materialImage":{"showName":"内容图","width":520,"height":360,"maxSizeKb":600,"required":false},"iconImage":{"showName":"图标","width":160,"height":160,"maxSizeKb":300,"required":false}}}'::jsonb, 100, 'ENABLED', '小程序首页默认广告页面', 'system', 'system'),
('MP_PAGE_ticket', 'ticket', '票务页', '{"enabledFields":["title","subtitle","backgroundImage","materialImage","jumpConfig"],"imageRules":{"backgroundImage":{"showName":"背景图","width":750,"height":320,"maxSizeKb":600,"required":false},"materialImage":{"showName":"内容图","width":520,"height":360,"maxSizeKb":600,"required":false}}}'::jsonb, 90, 'ENABLED', '小程序票务页广告页面', 'system', 'system')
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
('MP_SLOT_index_top_banner', 'index', 'index_top_banner', '顶部 Banner', '{"enabledFields":["backgroundImage","jumpConfig"],"imageRules":{"backgroundImage":{"showName":"背景图","width":750,"height":320,"maxSizeKb":600,"required":false}}}'::jsonb, 100, 'ENABLED', '首页顶部 Banner 广告位', 'system', 'system'),
('MP_SLOT_index_nav_grid', 'index', 'index_nav_grid', '八大导航', '{"enabledFields":["title","iconImage","jumpConfig"],"imageRules":{"iconImage":{"showName":"图标","width":160,"height":160,"maxSizeKb":300,"required":false}}}'::jsonb, 90, 'ENABLED', '首页导航入口广告位', 'system', 'system'),
('MP_SLOT_index_schedule', 'index', 'index_schedule', '节目单', '{"enabledFields":["title","subtitle","backgroundImage","jumpConfig","richTextHtml"],"imageRules":{"backgroundImage":{"showName":"背景图","width":750,"height":320,"maxSizeKb":600,"required":false}}}'::jsonb, 80, 'ENABLED', '首页节目单广告位', 'system', 'system'),
('MP_SLOT_index_hot_project', 'index', 'index_hot_project', '热门项目', '{"enabledFields":["title","subtitle","badgeText","materialImage","jumpConfig"],"imageRules":{"materialImage":{"showName":"内容图","width":520,"height":360,"maxSizeKb":600,"required":false}}}'::jsonb, 70, 'ENABLED', '首页热门项目广告位', 'system', 'system'),
('MP_SLOT_index_play_life', 'index', 'index_play_life', '吃喝玩乐', '{"enabledFields":["title","subtitle","badgeText","materialImage","jumpConfig","richTextHtml"],"imageRules":{"materialImage":{"showName":"内容图","width":520,"height":360,"maxSizeKb":600,"required":false}}}'::jsonb, 60, 'ENABLED', '首页吃喝玩乐广告位', 'system', 'system'),
('MP_SLOT_ticket_booking_banner', 'ticket', 'ticket_booking_banner', '购票 Banner', '{"enabledFields":["backgroundImage","jumpConfig"],"imageRules":{"backgroundImage":{"showName":"背景图","width":750,"height":320,"maxSizeKb":600,"required":false}}}'::jsonb, 100, 'ENABLED', '票务页购票 Banner 广告位', 'system', 'system'),
('MP_SLOT_ticket_product_recommend', 'ticket', 'ticket_product_recommend', '门票推荐', '{"enabledFields":["title","subtitle","badgeText","materialImage","jumpConfig"],"imageRules":{"materialImage":{"showName":"内容图","width":520,"height":360,"maxSizeKb":600,"required":false}}}'::jsonb, 90, 'ENABLED', '票务页门票推荐广告位', 'system', 'system')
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

UPDATE admin_mini_program_ad_slot
   SET field_config = '{"enabledFields":["backgroundImage","jumpConfig"],"imageRules":{"backgroundImage":{"showName":"背景图","width":750,"height":320,"maxSizeKb":600,"required":false}}}'::jsonb,
       updated_by = 'system',
       updated_at = CURRENT_TIMESTAMP
 WHERE slot_code IN ('index_banner', 'index_popup')
   AND deleted = FALSE;
