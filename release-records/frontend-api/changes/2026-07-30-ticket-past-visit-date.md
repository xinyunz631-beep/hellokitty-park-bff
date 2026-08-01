# 票务过去游玩日拦截（小程序无感）

## 基本信息

- 日期：2026-07-30
- 环境：uat → prod
- 影响端：小程序（接口行为兼容，无需改前端）
- 变更类型：后端防护

## 变更摘要

针对「手机日期偏慢 / 跨日挂起页」导致 `visitDate` 早于服务器今天仍可加购并支付、最终被智游宝拒单自动退款的问题：

1. `GET /api/bff/tickets/products`：`visitDate` 早于服务器今天（Asia/Shanghai）时返回空列表。
2. `POST /api/bff/tickets/products/calendar-batch` 与单日 calendar：过去日期强制 `saleStatus=NOT_SALEABLE` / SKU `closed`，`restrictionReason=游玩日期不能早于今天`。
3. 统一订单 confirm/create（含票务 quote 转确认）：`visitDate` 早于今天返回 `ORDER_VISIT_DATE_PASSED`。

## 错误码

| code | message |
| --- | --- |
| `ORDER_VISIT_DATE_PASSED` | 游玩日期不能早于今天，请重新选择游玩日期 |

## 小程序兼容说明

- 日历「今天」仍由端上本地计算，本次不改小程序。
- 端上已按 `saleStatus !== onSale` 禁用加购；过去日会被库存接口打成不可售。
- 若仍绕过加购直接确认/下单，由订单接口硬拦，避免付款后退款。
