# 2026-06-28 0 元优惠券订单退款跳过支付退款

## 背景

- 小程序订单 `TKT202606281448256CCD2BF9` 为优惠券全额抵扣后的免支付订单，支付流水为后端生成的 `BYPASS_ZERO*`。
- 用户在小程序订单详情点击退款时，请求 `/api/bff/orders/{orderNo}/refunds` 返回“退款金额不合法”。
- 原因是订单退款链路先校验 `refundAmount <= 0`，而 0 元免支付订单的 `payableAmountCent=0`，尚未进入后续 `BYPASS_*` 跳过 pay-service 退款的分支就被拦截。

## 后端变更

- `hellokitty-park-order-service`
  - 对 `payNo` 以 `BYPASS_` 开头且 `payableAmountCent=0` 的订单，允许 `refundAmountCent=0`。
  - 该类退款继续写订单退款记录、退票/关闭履约、返还已核销优惠券并更新订单终态。
  - 不调用 `pay-service` 的支付退款接口，支付退款结果记录为 `PAYMENT_BYPASSED/SKIPPED`。

## 前端影响

- 小程序和管理端无需改请求路径、字段或入参。
- 0 元优惠券订单退款不再提示“退款金额不合法”。
- 退款结果里 `refundAmountCent=0` 属于正常业务结果，表示只退券/关闭履约，没有支付金额原路退回。

## 验证

- 新增订单服务单测：
  - `UnifiedOrderServiceTest#refundShouldReturnCouponWithoutPaymentRefundWhenZeroPayOrderBypassed`
- 已通过完整订单服务单测：
  - `UnifiedOrderServiceTest`
- 已通过编译：
  - `hellokitty-park-order-service -am compile`

## 发布建议

- 需要发布模块：`order`。
- 发布后用 `TKT202606281448256CCD2BF9` 或新的 0 元券订单重试退款，确认接口返回成功、未调用 pay-service 支付退款、优惠券返还状态正确。
