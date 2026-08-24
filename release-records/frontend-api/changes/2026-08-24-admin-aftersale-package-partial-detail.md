# 2026-08-24 售后详情展示套餐部分退子项，审核通过不再误走整单退

## 背景

售后退款处理台对套餐部分退（如只退 `PKG_ITEM_TICKET_2`）有两处问题：

1. 详情只展示 `itemTitle` / 申请数量，售后 payload 里只有 `packageRefundItems[].itemNo`，没有商品名，页面看成「申请商品 -」。
2. 审核通过会把套餐部分退当成整单退：实付 0.01 的测试单退完金额后订单变 `REFUNDED`，并作废全部套餐赠券、把未选中的子项也标成已退。

UAT 复现：`RF20260824181155489S7222B` / `TKT20260824175222624S7222A`，申请金额 ¥0.01，payload 已有 `packageRefundItems=[{itemNo:PKG_ITEM_TICKET_2,quantity:1}]`。

## 变更

`GET /api/admin-config/orders/aftersales` 列表/详情同源：

- 套餐部分退回填 `itemTitle`（如 `指定日二日门票（2大1小） x1`）、`requestedQuantity`
- 透出 `packageRefundItems[]`：`itemNo/lineNo/itemName/itemType/itemTypeText/quantity`
- 现有详情弹窗读 `itemTitle`、`requestedQuantity` 即可看到部分退内容；有清单时也可渲染 `packageRefundItems[]`

`PATCH /api/admin-config/orders/aftersales/{id}/audit`：

- 审核打款会读取 `refundItems` / `requestedItems` / `packageRefundItems`，`lineNo` 也认 `itemNo`
- 只勾部分套餐子项时，即使核准金额等于剩余实付，订单也保持 `PART_REFUNDED`，只退所选子项，不把其余子项和赠券整单作废

## 前端影响

- hkp-admin 售后详情：`itemTitle`、申请数量会有部分退内容；可选展示 `packageRefundItems[]`
- 审核通过入参不变。本轮不改 hkp-admin 仓库

## 发布

待发 UAT `order,admin-config`。本轮不发 PROD。
