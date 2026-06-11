# 深大智游宝订单链路规则落地

- 日期：2026-06-11
- 影响端：小程序、商米核销 App、后端管理平台、调度任务
- 变更类型：三方调用顺序、补偿记录、核销口径、库存同步
- 涉及接口：`/api/bff/orders/**`、`/api/admin-config/coupon-verifications/**`、`/api/xxl-job/shenda/mall-inventory/sync`

## 业务规则

本次按甲方确认前的调用链路草案落地后端规则：

- 票务订单支付成功后，先调用智游宝出票，再调用深大订单上报。
- 智游宝出票失败时，订单不进入可用票状态，后端发起自动退款；后续仍需关注支付退款补偿。
- 智游宝出票成功但深大上报失败时，用户票务订单保持成功态，后端写入深大补偿记录，不要求前端退款。
- 商城、酒店、券购买等支付订单支付成功后上报深大；深大失败只进入补偿，不改变用户订单成功态。
- 票务退款先调用智游宝退票，支付退款成功后再上报深大退款；深大退款失败进入补偿。
- 商米 APK 只核销小程序 CRM 券，设备号作为交易员；核销时按实际抵扣金额上报深大券订单，不调用智游宝。
- 每天凌晨调度拉取深大商城商品库存，只按已匹配本地商品增量更新库存字段，不覆盖运营配置。

## 前端影响

### 小程序订单

统一订单接口入参不变：

```text
POST /api/bff/orders/confirm
POST /api/bff/orders
POST /api/bff/orders/{orderNo}/pay
POST /api/bff/orders/{orderNo}/refunds
```

前端需要按订单状态展示结果：

- 票务支付后只有智游宝出票成功才会进入可用票状态。
- 票务出票失败会进入失败退款链路，前端不要展示可核销票码。
- 深大上报失败不会直接反馈给用户侧订单失败。

### 商米核销 App

接口入参不变：

```text
POST /api/admin-config/coupon-verifications/verify
GET  /api/admin-config/coupon-verifications?deviceNo=...
```

语义调整：

- `couponCode` 表示小程序 CRM 券码，不再是智游宝电子券码。
- `deviceNo` 仍是必填，并作为交易员展示名。
- `couponName` 返回 CRM 券名称。
- 深大券订单上报失败但 CRM 本地核销成功时，响应 `status=SUCCESS`，`message` 包含“深大券订单待补偿”。

### 调度/运营

新增手动触发接口：

```text
POST /api/xxl-job/shenda/mall-inventory/sync?methodName=MALL_GOODS_STOCK_QUERY
```

响应字段：

| 字段 | 说明 |
| --- | --- |
| `methodName` | 本次调用的深大方法名 |
| `fetchedCount` | 深大返回库存条数 |
| `matchedCount` | 匹配到本地商品或库存行的条数 |
| `updatedCount` | 实际发生库存变更的条数 |
| `skippedCount` | 未匹配或无法更新的条数 |

## 后端实现摘要

- 新增订单深大补偿表 `park_order_thirdparty_compensation`，记录请求、响应、错误和重试状态。
- 订单支付后按场景调用智游宝和深大，并将深大失败写入补偿。
- 商米核销服务改为本地 CRM 券核销加深大券订单上报。
- 新增 XXL-JOB 深大商城库存同步服务和手动接口。

## 验证状态

- 本地静态检查：`git diff --check` 通过；新增触达 Java 文件 SQL 泄漏扫描通过。
- 本地定向测试：`~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-thirdparty-service -am -Dtest=CouponVerificationServiceTest,ZhiyoubaoGatewayClientVerificationTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过。
- 本地编译：`~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-order-service,hellokitty-park-admin-config-service,hellokitty-park-xxl-job-service,hellokitty-park-thirdparty-service -am compile` 通过。
- UAT 发布：待执行。
