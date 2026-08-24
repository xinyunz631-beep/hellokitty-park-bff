# 2026-08-24 套餐整单退款申请中子项也显示退款申请中

## 背景

整单退款申请后，主单是「退款申请中」，套餐明细子项仍是「待使用 / 待入园」且还能点「去使用」。

## 变更

整单退款申请中（售后 `pendingReview` 且没有 `packageRefundItems` 部分退清单，或主单 `REFUND_REQUESTED` / `AFTER_SALE`）：

- `packageItems[].status` = `REFUND_APPLYING`
- `statusText` = `退款申请中`
- `canUse` = false，`qrDisplayStatus` = `GRAY`

部分退申请只影响已选子项（仍是 `REFUNDING` / 退款中），未选子项保持待使用 / 待入园。

## 前端

直接展示 `statusText`。`canUse=false` 时不要再显示「去使用」。
