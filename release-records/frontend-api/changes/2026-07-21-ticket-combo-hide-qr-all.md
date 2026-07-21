# 套票订单统一隐藏二维码

## 基本信息

- 日期：2026-07-21
- 影响端：小程序、hkp-mp
- 变更类型：行为收紧 / 藏码范围扩大
- 关联：`2026-07-20-ticket-combo-package-person-daymode.md`、`2026-07-14-ticket-double-day-product-type-sms-voucher-hide.md`

## 变更摘要

此前仅 `productType=doubleDay`，以及 `productType=combo` 且 `dayMode=doubleDay` 的订单项隐藏二维码。当日套票（`combo + sameDay`）仍会返回 `ticketVouchers[]` 并展示二维码。

本轮调整：凡订单项快照 `productType=combo` 的套票，一律沿用双日票藏码规则——仍正常智游宝出票与短信，但订单列表/详情不返回对应 `ticketVouchers[]`。

## 接口影响

| 方法 | Path | 变更 |
| --- | --- | --- |
| GET | `/api/bff/orders**`、`/api/bff/orders/{orderNo}`、`/detail` | `attributes.productType=combo` 的订单项不再返回对应二维码凭证 |

## 前端动作

- hkp-mp 继续兼容空 `ticketVouchers`；套票订单详情不展示二维码，与双日票一致。

## 发布与验证

- 需发布：`order`（BFF 透传，通常无需单独发）
- 定向：`detailShouldHideComboSameDayVoucherLikeDoubleDay`、`detailShouldHideComboDoubleDayVoucherByDayModeSnapshot`
