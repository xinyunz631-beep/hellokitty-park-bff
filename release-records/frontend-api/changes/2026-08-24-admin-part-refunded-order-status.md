# 2026-08-24 控制台部分退订单显示部分退款

## 背景

小程序对 `orderStatus=PART_REFUNDED` 已经显示「部分退款」。管理端把 `PART_REFUNDED` 和退款中一起映射成 `refunding`，列表/详情订单状态都是「退款中」。

UAT：`TKT20260824175222624S7222A` 只退了门票子项，其余子项仍未使用，库状态是 `PART_REFUNDED`。

## 变更

`GET /api/admin-config/orders`、`GET /api/admin-config/orders/{id}`：

- 已完成部分退、且没有进行中售后：`orderStatus=partRefunded`，`orderStatusDisplay=部分退款`
- 退款申请中 / 打款中：仍是 `refunding` / 退款中
- 部分退完成后 `paymentStatus=paid`；`paymentSnapshot.refundStatus=partRefunded`

筛选新增 `orderStatus=partRefunded`。`refunding` 不再包含已完成的部分退。

## 前端影响

hkp-admin 订单列表/详情/快捷筛选要认 `partRefunded`，文案「部分退款」。不要再把这个状态画成退款中。本轮已改 `hkp-admin` 常量与快捷筛选。

## 发布

UAT 已发 `admin-config`、`hkp-admin`（脚本 `47d46c92` / `c34926e`）。本轮不发 PROD。
