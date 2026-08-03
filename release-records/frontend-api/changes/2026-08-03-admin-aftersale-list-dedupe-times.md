# 管理端售后退款列表去重与时间字段

## 变更

- 同订单已有 `admin_order_aftersale` 时，不再把 `park_order_refund` 合成 `REFUND_*` 第二行，避免售后金额看起来像退了两次。
- 售后列表/详情新增 `orderCreatedAt`（下单时间）；`appliedAt` 取售后创建时间。
- 前端列表展示「下单时间 / 申请时间 / 更新时间」；当更新时间与申请时间相同时，更新时间显示为 `-`。
- 售后 `memberName` / `memberPhone` 为空时回退订单联系人，避免会员列空白。

## 接口

- `GET /admin-api/.../aftersales` 列表项新增/校正字段：
  - `orderCreatedAt`
  - `appliedAt`（申请时间）
  - `updatedAt`（更新时间）

## 发布模块

- `admin-config`
- 管理端前端 `hkp-admin`
