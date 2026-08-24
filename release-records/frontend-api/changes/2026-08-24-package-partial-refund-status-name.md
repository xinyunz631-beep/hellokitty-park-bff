# 2026-08-24 套餐子项部分退、已退状态、退改规则与套餐改名

## 背景

1. 整单已退的家庭套餐，子项仍显示「未核销 / 未入园」，「去使用」还在。
2. 人工退款弹窗只能勾主套餐，不能按伪子项部分退。
3. 订单详情需要回传后台「预定与退改」的退款规则。
4. 商品名「家庭套餐1088元」和副标题不再使用，历史订单也要显示「家庭套餐」。

## 变更

### 小程序订单 / 套餐明细

`GET /api/bff/orders**`、`GET /api/bff/orders/{orderNo}`、`GET /api/bff/orders/{orderNo}/package-items/{itemNo}` 的 `packageItems[]` / `packageDetail`：

| 字段 | 说明 |
| --- | --- |
| `status` | 新增 `REFUNDING` / `REFUNDED` |
| `statusText` | 退款中 / 已退款；主单已整单退时未使用子项也显示已退款 |
| `qrDisplayStatus` | 退款中/已退款为 `GRAY` |
| `canUse` | 已退或退款中为 `false`，不要再展示「去使用」 |
| `canRefund` / `canRefundText` | 未使用可退；已退显示「已退款」 |
| `lineNo` | 等于 `itemNo`，给管理端勾选 |
| `refundAmountCent` | 子项维护结算价 × 数量 |
| `packageDetail.notice` | 购买须知（去 HTML） |
| `packageDetail.refundRule` | 后台退改规则，例如「入园后不可部分退；全部项目均未使用可整单退款。」 |
| `packageDetail.productTitle` / `items[].itemName` | 家庭套餐商品展示为「家庭套餐」，不再带 1088元 |

主单 `orderStatus=PART_REFUNDED` 文案仍是「部分退款」；`REFUNDED` 仍是「已退款」。

预订列表/详情：`HKP-PKG-FAMILY-1088` 的 `title=家庭套餐`，`subtitle` 为空，不要再渲染副标题。

### 管理端人工退款

`POST /api/admin-config/orders/{id}/manual-refund` 的 `refundItems[].lineNo` 可传套餐 `itemNo`（如 `PKG_ITEM_TICKET_2`）。

- 有 `packageItems[]` 时，弹窗勾子项，不要再勾主套餐那一行。
- 建议金额读所选子项 `refundAmountCent`，不超过剩余实付。
- 门票子项整份退：申请时按张向智游宝退票。
- 券类子项申请时作废对应券。
- 审核通过后退对应钱，订单 `PART_REFUNDED` 或 `REFUNDED`。

`GET /api/admin-config/orders/{id}` 的 `packageItems[]`：`canRefund=true` 且 `canRefundText=可退款`（未使用）；已退为「已退款」。

## 前端影响

- hkp-mp：已退子项读 `statusText` / `canUse` / `qrDisplayStatus`；退改规则读 `packageDetail.refundRule`；标题读「家庭套餐」，空副标题不展示。
- hkp-admin：人工退款有套餐子项时用 `packageItems[]` 勾选；金额/售后不要写死 `-`。

本轮不改 hkp-mp / hkp-admin 仓库。

## 发布模块

- `order`
- `admin-config`
- `promotion`

本轮只发 UAT，不合 PROD。
