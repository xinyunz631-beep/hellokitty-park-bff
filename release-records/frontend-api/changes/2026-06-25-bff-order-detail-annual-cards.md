# 2026-06-25 小程序订单详情年卡资产摘要

## 背景

hkp-admin `cfe3ba3` 在 `docs/codex/admin-api-requirements/mp-bff-requirements/ticket-annual-card-bff-required-interfaces-2026-06-25.md` 中要求小程序订单详情返回 `annualCards[]`，用于票务年卡购买后在订单详情页展示已创建的年卡资产。后端上一轮已落库 `member_annual_card`，但订单详情读模型尚未把该资产挂回 `BffOrderView`。

## 接口变化

- `GET /api/bff/orders/{orderNo}`
- `GET /api/bff/orders/{orderNo}/detail`

`BffOrderView` 新增：

- `annualCards[]`

字段包含：

- `cardId/cardNo`
- `orderNo/orderItemNo`
- `productCode/productName/skuId/skuName`
- `status/statusText`
- `holderName/holderMobileMasked/holderIdCardMasked`
- `validFrom/validTo/activatedAt`
- `entryMethods`
- `usageInstructionHtml`

## 前端影响

- 年卡票务订单支付成功并创建资产后，订单详情可直接读取 `annualCards[]` 展示年卡摘要。
- 普通门票、快速通、商城、酒店订单返回空数组。
- 手机号和证件号只返回脱敏展示值，前端不得要求原文。
- 年卡状态仍以后端 `status/statusText` 为准，前端不要按本地时间自行推断激活、过期或退款状态。

## 验证

- 本地 BFF 订单详情测试已覆盖 `annualCards[]` 透出。
- 已提交 `903de4e` 并合并到 `prod@2a96d89`。
- 待发布 `order,bff` 后，用真实年卡订单补充 UAT 响应样本。
