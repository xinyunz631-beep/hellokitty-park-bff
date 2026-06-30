# 小程序支付取消后订单取消闭环

## 背景

小程序拉起微信支付后，用户点击微信支付面板右上角 `X` 取消支付，原订单已进入 `PAYING` 并占用库存锁、优惠券锁。若前端不调用取消订单接口，再次提交会复用本地待支付订单或对同一 `PAYING` 订单再次拉起支付，容易命中旧支付流水冲突。

## 接口口径

| 接口 | 变化 |
| --- | --- |
| `POST /api/bff/orders/{orderNo}/pay` | 当订单已为 `PAYING` 时不再再次创建预支付流水，返回 `ORDER_PAYMENT_CANCEL_REQUIRED`，提示“上一次支付未完成，请取消订单后重新提交”。 |
| `POST /api/bff/orders/{orderNo}/cancel` | 继续用于取消 `PENDING_PAYMENT/PAYING` 订单；order-service 会释放库存锁并调用 promotion release 释放券锁。 |

## 前端配合

- 小程序 `requestPayment` 识别微信支付取消为独立 `canceled` 状态。
- 门票、酒店、商城确认单在支付取消后立即调用 `/api/bff/orders/{orderNo}/cancel`，并清除本地 `pendingOrder` 快照；用户再次点击提交会重新创建新订单号。
- 订单详情页“继续支付”取消后也调用 `/cancel` 并刷新详情，不再让旧 `PAYING` 订单继续被重复支付。

## 验证

- 本地 BFF 定向测试：`BffOrderControllerTest#payShouldRejectExistingPayingOrderWithoutCreatingNewPrepay` 通过。
- 本地 order-service 定向测试：`UnifiedOrderServiceTest#cancelShouldReleaseLocksAndPromotionForPayingOrder` 通过。
- 小程序源码检查脚本：`node scripts/check-payment-cancel-flow.mjs` 通过。

## 发布

- 后端需发布：`bff`、`order`。
- 小程序需上传：`hkp-mp`。
