# BFF 酒店商城票务统一订单接口

## 基本信息

- 日期：2026-06-09
- 分支：uat
- 提交：a68598c
- 发布环境：UAT
- 影响端：小程序
- 变更类型：新增 / 行为变更

## 变更摘要

新增小程序统一订单确认、创建、支付、取消、退款接口，酒店、商城、票务订单统一走服务端后台库存和优惠券闭环。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/bff/orders/confirm` | 无 | 新增确认单接口 | 下单前调用，展示服务端价格、库存和优惠 |
| POST | `/api/bff/orders` | 无 | 新增统一创建订单接口 | 提交用户选择项，不传价格 |
| POST | `/api/bff/orders/{orderNo}/pay` | 无 | 新增订单支付接口 | 创建订单后调用，获取 `prepay.payNo` |
| POST | `/api/bff/orders/{orderNo}/cancel` | 无 | 新增取消接口 | 未支付取消订单时调用 |
| POST | `/api/bff/orders/{orderNo}/refunds` | 无 | 新增退款接口 | 支付后申请退款时调用 |
| POST | `/api/bff/orders/submit` | 旧下单入口 | 保留兼容 | 新酒店/商城/票务订单建议切新接口 |

## 请求变化

- 新增字段：`OrderUnifiedRequest.items[].skuId`、`attributes.roomTypeId`、`attributes.checkInDate`、`attributes.checkOutDate`。
- 删除字段：无。
- 必填变化：统一订单接口前端不再提交商品名、价格、库存，服务端按后台配置取价。
- Header/鉴权变化：新增接口均为登录+签名。

## 响应变化

- 新增字段：`OrderConfirmResponse`、`BffOrderCreateResponse`、`BffOrderPaymentResponse`、`OrderOperationResponse`。
- 删除字段：无。
- 业务码/错误码：库存不足、场景不支持、支付金额不匹配、订单状态不允许取消/退款会返回业务错误码。
- 数据行为：订单号按 `TKT/MAL/HTL` 前缀区分业务；支付成功后服务端自动确认优惠券、库存锁和履约。

## 前端改造

- 是否需要改造：需要。
- 改造点：酒店、商城、票务下单页从旧 `/submit` 切到确认单、创建单、支付单三步；订单详情和列表可继续复用原接口。
- 兼容策略：旧 `/api/bff/orders/submit` 保留，已有票务页面可逐步迁移。

## 验证记录

- 环境：UAT。
- 请求：`GET https://hellokitty-uat.yoursite.xin/bff/actuator/health`。
- 结果：`200`，`status=UP`。
- 请求：`POST https://hellokitty-uat.yoursite.xin/api/bff/orders/confirm`，不带 Token。
- 结果：`401 AUTH_TOKEN_MISSING`，证明新 BFF 路由已发布且受登录保护。
- 请求：`POST https://hellokitty-uat.yoursite.xin/api/bff/auth/refresh`，传无效 refreshToken。
- 结果：`400 AUTH_REFRESH_TOKEN_INVALID`，证明 BFF 业务链路可达。
- 备注：本地相关模块 compile 通过；服务器侧 Jenkins job shell fallback 构建、重启 `admin-config/promotion/pay/order/bff` 并恢复健康。
