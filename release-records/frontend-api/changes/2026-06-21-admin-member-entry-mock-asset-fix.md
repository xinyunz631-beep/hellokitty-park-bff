# 管理端会员中心资产 mock 图和空值出参修正

## 基本信息

- 日期：2026-06-21
- 环境：UAT
- 影响端：后端管理平台、hkp-admin
- 变更类型：响应行为修复 / UAT mock 数据修正

## 变更摘要

`GET /api/admin-config/members/entries` 当前会把 `crm_entry_config_item` 里的 `null` 数值字段原样序列化出来，导致管理端列表把不适用的服务类入口显示成 `null K 币`。同时，UAT 里一批 `MOCKCRM_P1_*` 会员中心资产仍指向旧的 `/static/mock/crm/*.png` 图片地址，静态资源当前不可用，列表缩略图和详情图都会破图。

本次修正分两层：

1. `EntryItemView` 对 `null` 字段改为不出参，服务类入口不再把不存在的 K 币/金额字段以 `null` 透给前端。
2. 通过 Flyway 数据迁移 `V46__refresh_member_entry_mock_assets.sql` 直接修正 UAT `crm_entry_config_item` 里的 5 条 mock 资产，把旧图片替换成 UAT 已存在且可公开访问的 `/ng/` 静态图，并同步对齐快速通、生日权益、商城、酒店升级等演示字段。

## 涉及接口

- `GET /api/admin-config/members/entries`
- `GET /api/admin-config/members/entries/{id}`

## 涉及数据

- `MOCKCRM_P1_FASTPASS`
- `MOCKCRM_P1_BIRTHDAY`
- `MOCKCRM_P1_GROUP_SERVICE`
- `MOCKCRM_P1_MALL_GIFT`
- `MOCKCRM_P1_HOTEL_UPGRADE`

## 图片资源

| 资产 | URL |
| --- | --- |
| 快速通兑换 | `https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_family.jpg` |
| 生日月权益 | `https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_child.jpg` |
| 团队预约专属客服 | `https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_lobby_pool.jpg` |
| 会员周边精选 | `https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_family_room.jpg` |
| 主题酒店房型升级 | `https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_room_suite.jpg` |

## 验证记录

- 旧图 `https://hellokitty-uat.yoursite.xin/static/mock/crm/p1-birthday.png` 当前返回 `401`，不可直接作为公开图片资源使用。
- 新图片 URL 均返回 `200 image/jpeg`。
- 本地单测新增 `MemberAdminRepositoryTest.entryItemViewSerializationShouldOmitNullNumericFields`，确认 `pointsCost/originalPointsCost/priceCent/originalPriceCent` 为 `null` 时不会被序列化进 JSON。
- 待发布 UAT 后补接口回读证据：`/api/admin-config/members/entries?current=1&pageSize=8` 中 `MOCKCRM_P1_GROUP_SERVICE` 不再出现 `pointsCost: null`，且 5 条 mock 资产不再返回 `/static/mock/crm/*.png`。
