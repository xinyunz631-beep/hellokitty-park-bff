# 2026-08-24 退换/售后角标只计退款中 + 套餐退款作废赠券

## 背景

1. 小程序「退换/售后」角标把已退款成功订单也算进去，数量虚高。
2. 套餐整单退款后，`PACKAGE_GRANT` 发放的会员券仍保持 `AVAILABLE`，可继续核销。

## 变更

### 角标 / 订单 Tab 计数（order + bff）

`aftersale` 计数与列表过滤改为只包含退款中：

- 保留：`REFUND_REQUESTED` / `REFUNDING` / `PART_REFUNDED` / `AFTER_SALE`，以及进行中的售后申请
- 排除：整单 `order_status=REFUNDED`（即使售后单仍停在 `approved`/`pendingReview` 也不计入）

已退款成功订单仍可在「全部」列表查看。

接口不变：`GET /api/bff/orders/status-counts` 的 `tabCounts.aftersale` / `tabs[].aftersale`。

### 套餐退款作废赠券（promotion + order）

整单退款成功后新增内部调用：

`POST /api/promotion/internal/coupons/void-package-grant`

按 CRM `extra_payload.giftId=orderNo` + `source=PACKAGE_GRANT` 作废未核销券（CRM + promotion），并把 `park_package_fulfillment.status` 标为 `REFUNDED`。

## 前端影响

- 小程序无需改字段；刷新会员页后角标应变小（只剩退款中）。
- 管理端「优惠券追溯」仍只看下单抵扣券；套餐赠券作废结果看券资产状态 `VOIDED`。

## 发布模块

- `promotion`
- `order`
- `bff`

本轮只发 UAT，不合 PROD。
