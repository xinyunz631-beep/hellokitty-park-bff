# 2026-08-24 套餐限购 1 份

## 背景

家庭套餐 `HKP-PKG-FAMILY-1088` 的 `skuRules[].maxQuantity` 原为 2，小程序可加到 2 份；业务要求套餐限购 1 份。

## 变更

1. UAT 商品配置：`admin_ticket_product.sku_rules[0].maxQuantity = 1`（小程序数量选择器读该字段）。
2. 下单校验：`productType=package` 时购买数量不得超过 1（按 sku 配置与 1 取较小值封顶），超出返回 `ORDER_PACKAGE_QUANTITY_EXCEEDED`。

## 前端影响

- 小程序无需改接口字段；刷新商品详情后 `maxQuantity` 应为 1。
- 若仍显示可买 2，清缓存/重进详情页。

## 发布模块

- `order`（本轮只发 UAT，不合 PROD）
