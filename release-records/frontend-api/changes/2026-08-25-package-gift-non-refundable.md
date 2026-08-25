# 2026-08-25 套餐赠品不可退，结算价跟目录

## 背景

家庭套餐 `HKP-PKG-FAMILY-1088` 重新拆分结算价：餐饮 390、门票 400、旅拍 298，合计 1088。速享卡、见面会、剧场优惠卡、商品抵扣券为赠品，结算价 0，后台退款勾选应置灰。

## 变更

票务商品 `packageItems[]` 新增：

| 字段 | 说明 |
| --- | --- |
| `gift` | `true` 表示赠送项目；保存时结算价强制为 0 |

订单详情 `packageItems[]` / 小程序套餐子项新增或调整：

| 字段 | 说明 |
| --- | --- |
| `gift` | 是否赠品 |
| `unitSettlePriceCent` | 优先读套餐目录，旧订单也会跟目录改价 |
| `canRefund` | 赠品固定 `false` |
| `canRefundText` | 赠品为 `赠送项目不退款` |
| `refundableQuantity` | 赠品为 `0` |

人工退款勾选赠品时，后端拒绝：`ORDER_REFUND_ITEM_INVALID` / `赠送项目不退款`。

## 前端影响（hkp-admin）

1. 票务商品套餐子项增加「赠送项目」开关；勾选后结算价按 0 保存。
2. 订单人工退款弹窗：赠品行仍展示，复选框置灰，不要从列表里过滤掉。
3. 订单详情售后列读 `canRefundText`（赠品显示「赠送项目不退款」）。
4. 金额列读覆盖后的 `unitSettlePriceCent` / `totalAmount`。

付费三项特殊情况仍仅工作人员可退，游客不能自助发起。

## 发布模块

- `admin-config`（Flyway V119 改目录价）
- `order`
- `bff`（商品 DTO 多 `gift` 字段，无单独逻辑）
- `hkp-admin`
