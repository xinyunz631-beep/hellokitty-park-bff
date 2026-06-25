# 小程序订单确认错误码透传

日期：2026-06-13

## 影响范围

- 小程序订单确认：`POST /api/bff/orders/confirm`
- 小程序统一创建订单：`POST /api/bff/orders`
- 小程序订单支付、取消、退款、查询：`/api/bff/orders/**`
- 订单服务票务、商城、酒店确认单 SQL 读取后台商品配置

## 变更内容

- 修复订单服务后台商品 SQL 中 PostgreSQL JSONB 渠道判断，改为 `jsonb_exists(...)`，避免 MyBatis/JDBC 将 `?` 操作符误识别为参数占位导致 `/api/order/orders/confirm failed`。
- BFF 订单接口捕获 order/pay 服务 Feign 业务错误，并解析下游 `ApiResponse.code/message` 返回给小程序。
- 小程序不再只能看到 `/api/bff/orders/confirm failed` 这类泛化错误；未发布票务、无库存、订单不存在等场景会返回后端稳定业务码。

## 前端影响

- 请求入参不变，仍需要 `Authorization: Bearer <accessToken>`。
- 如果选择后台展示但未正式发布的票务商品，确认单会返回订单服务业务错误，例如：
  - `code`: `ORDER_TICKET_NOT_AVAILABLE`
  - `message`: `票项不可售或库存不存在`
- 如果已发布商品所选日期库存不足，确认单会返回：
  - `code`: `ORDER_STOCK_NOT_ENOUGH`
  - `message`: `库存不足：<商品名>`
- 前端仍应按 `publishStatus` 禁用 `draft`、`pendingReview` 商品的购买入口；后端继续做二次校验。

## 验证

- 本地已通过：`~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-order-service,hellokitty-park-bff-service -am compile`。
- UAT 需发布 `order-service`、`bff-service` 后复测。
