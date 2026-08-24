# 2026-08-24 管理端套餐伪子项透出金额与售后文案

## 背景

管理端订单详情套餐子订单行「金额」「售后」列显示 `-`。库里 `park_package_fulfillment.payload` 已有 `unitOriginalPriceCent` / `unitSettlePriceCent`，但管理端详情 `packageItems[]` 未透出；控制台前端也对 `lineKind=package` 写死了 `-`。

## 变更

`GET /api/admin-config/orders/{id}` 的 `packageItems[]` / `packageDetail.items[]` 每项新增：

| 字段 | 说明 |
| --- | --- |
| `unitOriginalPriceCent` | 子项配置原价（分） |
| `unitSettlePriceCent` | 子项配置结算价（分） |
| `unitPrice` | 同 `unitSettlePriceCent`，兼容商品表 `unitPrice` |
| `totalAmount` / `amountCent` | `unitSettlePriceCent * quantity`（分） |
| `canRefund` | 固定 `false`（伪子单不可独立退） |
| `canAfterSale` | 固定 `false` |
| `canRefundText` | `不可单独退款` |
| `canAfterSaleText` | `随主单售后` |

## 前端影响（hkp-admin）

订单详情商品表里 `lineKind === 'package'` 时：

1. **金额**：不要再写死 `-`；读 `packageItem.totalAmount` / `amountCent`（分）格式化展示，例如 `formatCurrency(amountCent / 100)`。
2. **售后**：不要再写死 `-`；展示 `packageItem.canRefundText` / `canAfterSaleText`（或按 `canRefund`/`canAfterSale` 渲染 Tag）。
3. `buildOrderDetailLines` 里不要把 `totalAmount`/`canRefund` 强制写成 `0`/`false` 后丢弃后端字段；应透传 `packageItems` 上的金额与售后文案。

主单「人工退款申请」仍按整单退，不按伪子项拆退。

## 数量口径（与小程序一致）

- 家庭门票子项 `quantity=1`（一份家庭票），券张数看小程序侧 `ticketVouchers` / `voucherCount`
- 快速通/见面会/剧场 `quantity` 为配置份数（本单为 3）

## 发布模块

- `admin-config`（本轮只发 UAT，不合 PROD）
