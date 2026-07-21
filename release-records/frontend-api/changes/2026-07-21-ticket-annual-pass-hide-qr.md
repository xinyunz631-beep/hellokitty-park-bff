# 年卡订单隐藏智游宝二维码

## 基本信息

- 日期：2026-07-21
- 影响端：小程序、hkp-mp
- 变更类型：行为收紧 / 藏码范围扩大

## 变更摘要

年卡支付成功后除本地 `ANNUAL_CARD_ASSET` 外还会推智游宝 `TICKET_CODE`。订单详情此前会把智游宝二维码放进 `ticketVouchers[]`，与「查看年卡」入口并存。

本轮调整：年卡订单项对应的票码凭证一律不返回二维码；仍保留 `annualCards[]` 与短信出票，小程序只展示年卡入口。

## 接口影响

| 方法 | Path | 变更 |
| --- | --- | --- |
| GET | `/api/bff/orders**`、`/api/bff/orders/{orderNo}`、`/detail` | `productType=annualPass` / 年卡履约项不再返回对应 `ticketVouchers[]` 二维码 |

## 前端动作

- hkp-mp 继续兼容空 `ticketVouchers`；年卡详情走「查看年卡」，不展示二维码。

## 发布与验证

- 需发布：`order`
- 定向：`detailShouldHideAnnualPassZhiyoubaoTicketCodeVoucher`
