# 智游宝退票回调自动退款不再被 REFUNDING 套餐子项拦截

## 背景

小程序申请退款（refund-apply-void-fastpass）会把套餐全部子项置为 `REFUNDING` 并即时向智游宝发起退票。智游宝审核通过后推送 `RETREAT_SUCCESS` 回调，order-service 消费回调走自动退款时抛出 `套餐子项已在退款中或已退`，消息被拒收进入 DLQ，售后单停在 `pendingReview`，用户退款不到账。生产实例：`TKT202608311931469259J222G`。

## 根因

`refundLockedOrder` 通过 `packageRefundItemsOf` 解析套餐子项；智游宝回调退款请求只带订单门票行号（`LINE-1`），匹配不到套餐子项号（`PKG_ITEM_*`），得到空集合后走了 `assertRefundable(orderNo)`（默认不允许 `REFUNDING`），直接抛错。

## 修复

`packageRefundItemsOf`：套餐单请求行号匹配不到套餐子项时，回退为 `allRefundablePackageItems(orderNo, allowPendingRefund)`。套餐限购 1 份、整单退款，行为与售后审核通过路径一致。

## 影响接口

- MQ `order.zhiyoubao.status.callback`（order-service 消费智游宝状态回调）
- 间接：`POST /api/bff/orders/{orderNo}/refund-apply` 申请后的自动退款

## 验证

- 新增 `UnifiedOrderServiceTest#zhiyoubaoReturnCallbackShouldRefundPackageOrderWithRefundingItems`
- `UnifiedOrderServiceTest` 128 项全部通过
