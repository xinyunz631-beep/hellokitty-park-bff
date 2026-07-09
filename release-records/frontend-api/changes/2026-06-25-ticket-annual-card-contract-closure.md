# 2026-06-25 票务年卡与混合履约契约闭环

## 背景

hkp-admin `bf372415` 补充票务年卡闭环接口契约，要求后端补齐商品履约字段、年卡资产查询/激活、会员档案年卡摘要、小程序我的年卡，以及普通门票、快速通、年卡混合订单按行履约。

## 影响端

- 后端管理平台、hkp-admin
- 小程序、hkp-mp

## 接口变化

- `GET/POST/PUT /api/admin-config/ticket/products/**`
  - `TicketProductView` 和 `TicketProductUpsertRequest` 新增 `fulfillmentType/realNameRequired/requiredFields/travelerSlotMode/verificationMethods/entryMethods/usageInstructionHtml/cardRule`。
  - `fulfillmentType` 支持 `TICKET_VOUCHER`、`LOCAL_FAST_PASS_VOUCHER`、`ANNUAL_CARD_ASSET`。
- `GET /api/admin-config/ticket/annual-cards`
- `GET /api/admin-config/ticket/annual-cards/{cardId}`
- `POST /api/admin-config/ticket/annual-cards/{cardId}/activate`
  - 仅 `PENDING_ACTIVATION` 年卡可激活，后端按 `cardRule` 计算有效期并记录操作日志。
- `GET /api/admin-config/members/profiles/{memberNo}`
  - 详情新增 `annualCards[]` 摘要。
- `GET /api/bff/members/annual-cards`
- `GET /api/bff/members/annual-cards/{cardId}`
  - 当前会员身份由 BFF token 注入，前端不得传 `memberNo/openId/externalUserId`。
- `GET /api/bff/orders/{orderNo}`、`GET /api/bff/orders/{orderNo}/detail`
  - 年卡票务订单详情新增 `annualCards[]`，返回已创建的年卡资产摘要。

## 运行时行为

- 票务订单支付成功后按订单行拆分履约：
  - `TICKET_VOUCHER` 调智游宝出票。
  - `LOCAL_FAST_PASS_VOUCHER` 生成本地快速通票码。
  - `ANNUAL_CARD_ASSET` 创建会员年卡资产，初始状态 `PENDING_ACTIVATION`。
- 智游宝 `goodsCode` 校验只作用于普通门票行，快速通和年卡不再被整单误拦。
- 订单退款会同步关闭年卡资产，状态置为 `REFUNDED`。
- 年卡状态由后端维护，前端不得按本地时间自行推断过期或激活状态。

## 数据库

- 新增迁移 `V57__create_member_annual_card_contract.sql`。
- `admin_ticket_product` 新增履约和年卡规则字段。
- 新增 `member_annual_card` 年卡资产表。

## 发布/验证

2026-06-25 已先在 UAT 和生产执行 `V57__create_member_annual_card_contract.sql`。两库回读一致：`admin_ticket_product` 新增字段 8/8，`ticket_product_nulls=0`，`member_annual_card` 已存在，年卡约束 2 个、索引 4 个；履约类型分布为 `ANNUAL_CARD_ASSET=3`、`LOCAL_FAST_PASS_VOUCHER=8`、`TICKET_VOUCHER=27`。

Jenkins 发布尚未执行；待发布 `admin-config`、`bff`、`order` 后补充接口级验证结果。
