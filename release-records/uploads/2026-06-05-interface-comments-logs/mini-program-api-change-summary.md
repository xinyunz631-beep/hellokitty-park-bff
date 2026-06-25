# 小程序前端接口变动说明

## 结论

本次没有改变小程序接口契约。接口 URL、请求字段、响应字段、业务码、鉴权方式和签名规则均保持不变。

本次主要变更为：

- 补齐后端 Controller 的 OpenAPI 注释，便于 Swagger 文档查看和接口审核。
- 补齐接口入口日志，日志只记录非敏感业务标识和调用场景。
- 输出当前系统接口调用链路时序图，便于前端审核调用环节。

## 前端是否需要改造

前端小程序无需改造调用代码。

需要关注的只有接口文档展示更完整，以及后端日志排查能力增强。联调时仍按原接口、原参数、原鉴权方式调用。

## 涉及小程序 BFF 接口

### 登录鉴权

- `POST /api/bff/auth/mini-program/login`
- `POST /api/bff/auth/refresh`
- `POST /api/bff/auth/logout`

### 内容与购票菜单

- `GET /api/bff/cms/resources`
- `GET /api/bff/cms/resources/{slotCode}`
- `GET /api/bff/purchase/menus`
- `GET /api/bff/purchase/menus/{menuNo}`
- `GET /api/bff/purchase/resources`

### 会员 CRM

- `GET /api/bff/crm/center`
- `GET /api/bff/crm/profile`
- `POST /api/bff/crm/profile`
- `GET /api/bff/crm/addresses`
- `POST /api/bff/crm/addresses`
- `POST /api/bff/crm/addresses/delete`
- `POST /api/bff/crm/addresses/default`
- `GET /api/bff/crm/member-code`
- `POST /api/bff/crm/legacy-bind`
- `GET /api/bff/crm/p1/mall`
- `GET /api/bff/crm/p1/coupons`
- `GET /api/bff/crm/p1/exchanges`
- `GET /api/bff/crm/p1/hotels`
- `GET /api/bff/crm/p1/services`
- `GET /api/bff/crm/p1/items/{itemNo}`

### 优惠、下单和支付

- `POST /api/bff/promotion/quote`
- `POST /api/bff/promotion/lock`
- `POST /api/bff/promotion/confirm`
- `POST /api/bff/promotion/release`
- `GET /api/bff/promotion/coupons/available`
- `POST /api/bff/orders/submit`
- `GET /api/bff/orders`
- `GET /api/bff/orders/{orderNo}`
- `POST /api/bff/pay/prepay`
- `GET /api/bff/pay/payments/{payNo}`

### 调度触发

- `POST /api/bff/xxl-job/holiday/sync`

## 本次未变更项

- 未新增前端必传字段。
- 未删除或重命名前端字段。
- 未调整响应结构。
- 未调整接口路径。
- 未调整登录态、Token、Header 或签名规则。
- 未改变微信、支付宝支付拉起和订单查询的前端调用方式。

## 后端日志规则

本次新增日志只记录排障所需的低敏业务信息，例如：

- `orderNo`
- `payNo`
- `sceneType`
- `menuNo`
- `slotCode`
- `itemNo`
- `bodySize`
- `formKeys`

日志不会打印以下敏感内容：

- 手机号
- Token 或 refreshToken
- 微信登录 code
- 用户证件号
- 完整支付回调报文
- 完整请求体

## 调用链路图

接口调用链路时序图源码和图片已放在：

- `docs/diagrams/current-system-interface-call-chain.md`
- `docs/diagrams/current-system-interface-call-chain/`

前端审核建议优先查看以下图片：

- `01-security-entry.png`：安全入口和鉴权链路
- `02-auth-login-refresh-logout.png`：登录、刷新、退出链路
- `03-bff-page-read.png`：首页内容和购票菜单读取链路
- `04-member-crm.png`：会员资料和地址链路
- `05-promotion-lifecycle.png`：优惠试算、锁定、确认、释放链路
- `06-order-submit.png`：下单链路
- `07-pay-prepay-query-callback.png`：支付拉起、查询、回调链路

## 联调建议

前端可按原流程回归：

- 小程序登录、刷新登录态、退出登录。
- 首页内容位、购票菜单、购票资源读取。
- 会员中心、资料保存、地址列表、地址保存、默认地址、删除地址。
- 优惠券可用列表、优惠试算、锁券、解锁。
- 下单、支付拉起、支付结果查询。

如联调出现异常，请提供接口路径、请求时间、`orderNo` 或 `payNo`，后端可直接通过新增日志定位链路。
