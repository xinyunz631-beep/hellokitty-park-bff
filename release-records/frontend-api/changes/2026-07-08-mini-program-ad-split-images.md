# 小程序广告图片字段独立存储

日期：2026-07-08

## 背景

首页“吃喝玩乐”广告需要同时维护入口方图和详情页横版头图。原实现只有 `image_url/mobile_image_url` 两个物理列，`backgroundImage/iconImage` 都映射到 `image_url`，导致管理后台详情里三张图串在一起。

## 变更

- `admin_mini_program_ad` 新增 `background_image/material_image/icon_image` 三列。
- 管理端广告详情、列表、可见读取和小程序 runtime 读取都返回独立的 `backgroundImage/materialImage/iconImage`。
- 广告保存按资源位 `fieldConfig.enabledFields` 写入对应图片列，兼容 `imageUrl/mobileImageUrl` 但不再用背景图污染图标字段。
- 小程序资讯详情页头图优先读取 `backgroundImage`，列表卡片仍优先读取 `materialImage`。

## 发布后数据修复

执行：

`release-records/uploads/2026-07-08-mini-program-ad-images/fix_index_play_life_background_images.sql`

该 SQL 将 `index_play_life` 9 条广告的 `background_image` 更新为老系统 `detailImageUrl` 横版头图，并保留入口方图作为 `material_image/icon_image`。

## 验证

- `mvn -pl hellokitty-park-admin-config-service,hellokitty-park-menu-service -am -DskipTests compile`
- 生产发布后验证：
  - `GET /api/admin-config/content/mini-program/ads/{id}`：`backgroundImage` 为横版头图，`materialImage/iconImage` 为入口方图。
  - `GET /api/bff/content/mini-program/ads/{adNo}`：同上，小程序详情页头图读取 `backgroundImage`。
