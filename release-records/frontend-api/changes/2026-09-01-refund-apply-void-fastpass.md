# 小程序申请退款即门店退票并失效快速通

日期：2026-09-01

## 背景

套餐小程序申请退款后钱仍待审，但门店门票应按实际张数立刻退智游宝；快速通二维码也要马上失效，避免待审期间还能核销。

## 变更

- 套餐父行数量 1 时，按未退智游宝履约张数门店退票，不再只退 1 张。
- 申请退款时把未使用的快速通/门票码写成 `voided`，验票机不能再核。
- 驳回申请只恢复本地快速通码；智游宝已退票不恢复。

## 前端影响

- 无新字段。申请退款后快速通码按已作废/退款中展示，不可扫。
- 售后仍是 `pendingReview`，不自动退款。

## 验证

- `UnifiedOrderServiceTest#createRefundApplicationShouldReturnAllPackageZhiyoubaoTicketsAndVoidFastPassQr`
- `UnifiedOrderServiceTest#rejectRefundApplicationShouldRestoreLocalFastPassQrOnly`
