# 票务中心 UAT mock 图片修正

## 基本信息

- 日期：2026-06-10
- 环境：UAT
- 影响端：小程序、后端管理平台
- 变更类型：业务 mock 数据修正

## 变更摘要

票务中心商品列表原先全部指向同一张旧图片 `https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg`，该静态资源在 UAT 返回 `404`，导致前端票务商品图片破图。本次从公开乐园图片源选取 3 张票务/游乐场景图片，上传到 UAT 静态资源路径，并更新票务商品 mock 数据。

## 图片资源

| 用途 | URL |
| --- | --- |
| 亲子套票 | `https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_family.jpg` |
| 单日儿童票 | `https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_child.jpg` |
| 单日成人票 | `https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_adult.jpg` |

## 涉及数据

- 票务商品：`MENU_TICKET_FAMILY_2P1C`
- 票务商品：`MENU_TICKET_CHILD_1DAY`
- 票务商品：`MENU_TICKET_ADULT_1DAY`

## 验证记录

- 旧静态图 `2f87c96ee684f066feab967a35f2ef9a.jpg` 返回 `404`。
- 新静态图片 URL 均返回 `200 image/jpeg`。
- 版本化数据迁移：`V29__refresh_ticket_mock_images.sql`。
- UAT 已执行同源 SQL：票务商品更新 3 条。
- UAT 回读：`GET /api/admin-config/mini-program/tickets/products` 返回 3 条票务商品，`coverImages` 均切到 `/ng/ticket/mock-20260610/`；旧图 `2f87c96ee684f066feab967a35f2ef9a.jpg` 未再出现。
