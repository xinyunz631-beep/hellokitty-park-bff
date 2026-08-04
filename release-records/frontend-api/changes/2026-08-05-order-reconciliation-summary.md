# 财务对账筛选汇总

## 变更
- `GET /api/admin-config/orders/reconciliation` 响应增加 `summary`
  - `paidAmountCent` / `refundAmountCent` / `netAmountCent`
  - `paymentEntryCount` / `refundEntryCount`
- 汇总与列表共用当前筛选条件（时间、业态、渠道、状态等）

## 前端适配
- 对账表工具栏展示「支付合计 / 退款合计 / 净收款」

## 发布模块
- `admin-config`
- `hkp-admin`
