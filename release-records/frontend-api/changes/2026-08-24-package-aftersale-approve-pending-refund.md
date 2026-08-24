# 2026-08-24 套餐部分退审核允许完成已申请子项

## 背景

套餐人工退款申请时会把所选伪子项标成 `REFUNDING` 并先退智游宝/作废券。审核通过再调订单 `/refunds` 打款时，同一批子项被当成「当前不可退」，控制台报 `/aftersales/{id}/audit failed`。

UAT 复现：`RF20260824165749371S7222K` / `TKT20260824165446667S72223`，订单返回 `ORDER_REFUND_ITEM_INVALID`「套餐子项当前不可退：餐饮家庭套餐（城堡餐厅）」。Feign 400 被熔断包装成 `NoFallbackAvailableException`，页面只看到接口 failed。

## 变更

- 审核打款（`POST /api/order/orders/{orderNo}/refunds`）允许所选套餐子项已是 `REFUNDING`，通过后标 `REFUNDED`。
- 新申请（`refund-applications` / 人工退款申请）仍拒绝已在退款中或已退的子项。
- 已核销、已退款子项仍不可退。
- 管理端审核失败时解开熔断包装，把订单服务原文案回给控制台，不再只显示 `audit failed`。

## 前端影响

路径和入参不变。审核通过后同一张售后单可再点一次；成功后售后完结、资金按核准金额退。若仍失败，弹窗应能看到订单侧中文原因。

## 发布

待发 UAT `order,admin-config`。本轮不发 PROD。
