# 2026-06-25 票务年卡规则快照兼容履约修复

## 背景

生产验证发现已支付年卡订单 `TKT202606251814147FC1992A` 在后台订单详情可见，但年卡激活列表和会员详情年卡资产为空。生产库回读显示订单行已正确携带 `categoryId=annualPass`、`fulfillmentType=ANNUAL_CARD_ASSET`，但支付后履约失败，`park_order_fulfillment` 和 `member_annual_card` 均未写入。

失败事件为 `FULFILLMENT_FAILED`，原因 `订单 JSON 字段解析失败`。根因是订单行 `attributes.cardRule` 存在历史兼容形态 `{validMonths=12, entryMethods=[ID_CARD, PHYSICAL_CARD], ...}`，不是标准 JSON；年卡履约按 JSON 解析规则快照，导致资产创建前失败。

## 影响端

- 小程序、hkp-mp
- 后端管理平台、hkp-admin

## 接口变化

无新增路径、无入参和响应字段变化。

受影响接口的运行时结果修复：

- `POST /api/bff/orders`
- `GET /api/bff/orders/{orderNo}`、`GET /api/bff/orders/{orderNo}/detail`
- `GET /api/admin-config/ticket/annual-cards`
- `GET /api/admin-config/members/profiles/{memberNo}`

## 运行时行为

- 年卡订单支付成功后，`cardRule` 为标准 JSON 或 `{key=value}` 兼容字符串时，均可创建 `member_annual_card` 年卡资产。
- `cardRule` 兼容字符串会转成结构化规则快照，保留 `validMonths/entryMethods/activationRequired` 等值，后台激活时仍按规则计算有效期。
- 年卡订单不会落入智游宝出票；仍按 `ANNUAL_CARD_ASSET` 创建本地年卡资产。
- 年卡资产状态为 `PENDING_ACTIVATION`；履约表 `park_order_fulfillment.fulfillment_status` 使用现有约束允许的 `WAIT_USE`，避免生产写入撞状态约束。

## 验证

- 生产库已确认问题单支付后无 `park_order_fulfillment`、无 `member_annual_card`，订单状态为 `FULFILLING/FAILED`，失败事件为 `订单 JSON 字段解析失败`。
- 本地新增 `UnifiedOrderServiceTest.handlePaymentPaidShouldCreateAnnualCardAssetWhenCardRuleUsesLooseMapString` 覆盖生产订单属性形态。
- 已提交 `uat@668f7bf` 并合并 `prod@1c2edee`。
- 已执行：
  - `mvn -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`

## 发布说明

需要发布 `order` 模块。已失败的生产订单不会仅靠代码发布自动生成资产，需要发布后执行履约补偿或按生产补数方案为该单创建年卡资产。
