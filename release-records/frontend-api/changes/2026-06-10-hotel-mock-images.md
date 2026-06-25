# 酒店 UAT mock 图片修正

## 基本信息

- 日期：2026-06-10
- 环境：UAT
- 影响端：小程序、后端管理平台
- 变更类型：业务 mock 数据修正

## 变更摘要

酒店资料和房型原先全部指向同一张旧图片，展示效果像假数据。本次从公开酒店图片源选取 5 张酒店/客房/公共区图片，上传到 UAT 静态资源路径，并更新酒店资料和房型 mock 数据。

## 图片资源

| 用途 | URL |
| --- | --- |
| 酒店外景 | `https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_resort_exterior.jpg` |
| 公共区/泳池 | `https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_lobby_pool.jpg` |
| 家庭/大床房 | `https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_room_deluxe.jpg` |
| 套房 | `https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_room_suite.jpg` |
| 亲子休闲区 | `https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_family_room.jpg` |

## 涉及数据

- 酒店资料：`HKP-HOTEL-001`
- 房型：`room_family_theme`
- 房型：`room_kitty_suite`
- 房型：`HKP-HOTEL-001-ROOM-FAMILY-SUITE`
- 房型：`HKP-HOTEL-001-ROOM-KITTY-DELUXE`

## 验证记录

- 静态图片 URL 均返回 `200 image/jpeg`。
- 版本化数据迁移：`V28__refresh_hotel_mock_images.sql`。
- UAT 已执行同源 SQL：酒店资料更新 1 条，房型更新 4 条。
- UAT 回读：`GET /api/admin-config/mini-program/hotels/HKP-HOTEL-001` 返回 4 个 `/ng/hotel/mock-20260610/` 图片 URL。
- UAT 回读：`GET /api/admin-config/mini-program/hotels/HKP-HOTEL-001/rooms` 返回 4 个房型，图片引用均为 `/ng/hotel/mock-20260610/`；旧图 `2f87c96ee684f066feab967a35f2ef9b.jpg` 未再出现。
