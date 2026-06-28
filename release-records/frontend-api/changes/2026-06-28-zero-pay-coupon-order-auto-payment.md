# 2026-06-28 0 元优惠券订单自动免支付确认

## 背景

- UAT 管理端订单 `TKT202606281419000D6FDB5E` 使用优惠券后，商品金额 `0.01` 元、优惠券抵扣 `0.01` 元、应付金额 `0.00` 元。
- 该类订单创建后仍停留在 `PENDING_PAYMENT`，管理端显示“未支付/待支付”，但实际已经没有外部支付网关可回调。
- 原创建链路只负责写入 `CREATE -> PENDING_PAYMENT`，后续依赖支付成功消息调用 `handlePaymentPaid` 才会确认券、确认库存锁并触发履约。

## 后端变更

- `hellokitty-park-order-service`
  - 普通下单完成后，如果 `payableAmountCent <= 0`，自动生成 `BYPASS_ZERO*` 免支付流水。
  - 复用现有支付生命周期：写入 `PAYMENT_STARTED`、`PAYMENT_PAID` 事件，调用 `updatePaid` 设置订单为 `PAID`。
  - 同步确认库存锁，并调用 promotion confirm，把已锁定优惠券确认成订单已使用。
  - 最后复用 `fulfillAfterPaid`，让票务/酒店/商城继续走原有履约链路。

## 前端影响

- 小程序和管理端无需改请求路径、字段或状态判断。
- 新创建的 0 元应付订单，订单详情、订单列表、管理端订单查询和支付事件会显示已支付/待履约，而不是未支付/待支付。
- `payNo` 会是后端生成的 `BYPASS_ZERO*`，表示免支付确认，不是微信/支付网关流水。

## 验证

- 新增订单服务单测：
  - `UnifiedOrderServiceTest#createShouldAutoBypassPaymentWhenCouponCoversPayableAmount`
- 已通过完整订单服务单测：
  - `UnifiedOrderServiceTest`

## 发布和补偿建议

- 需要发布模块：`order`。
- 发布后用优惠券全额抵扣的新票务订单回归：确认订单不再停在 `PENDING_PAYMENT`，管理端支付状态显示已支付，支付事件出现 `BYPASS_ZERO*`。
- 已经生成的 UAT 卡单（如 `TKT202606281419000D6FDB5E`）不能只手工改库；需通过订单支付成功补偿消息或等价补偿任务触发 `handlePaymentPaid`，确保同时完成优惠券确认、库存锁确认和履约出票。
