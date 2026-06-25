# 小程序门票订单恢复真实微信支付

日期：2026-06-18

## 影响范围

- 小程序统一创建订单：`POST /api/bff/orders`
- 小程序订单支付：`POST /api/bff/orders/{orderNo}/pay`
- 小程序订单详情：`GET /api/bff/orders/{orderNo}`
- pay-service 微信 JSAPI 预支付
- 订单服务智游宝出票链路

## 变更内容

- `TICKET` 场景创建订单后不再生成内部 `BYPASS_<orderNo>` 支付流水。
- `POST /api/bff/orders` 创建门票订单后返回待支付订单，不直接调用智游宝发码。
- `POST /api/bff/orders/{orderNo}/pay` 对门票订单恢复调用 pay-service 创建微信预支付，返回 `prepay.payNo` 和小程序拉起支付参数。
- 只有订单状态为 `PENDING_PAYMENT` 或 `PAYING` 时才允许创建预支付；已出票、已支付、已完成等状态再次调用 `/pay` 返回 `ORDER_PAYMENT_NOT_ALLOWED`。
- 支付成功后由 pay-service MQ 推动 order-service 确认优惠、确认库存锁并调用智游宝出票。

## 前端影响

- 门票下单不能只调用 `POST /api/bff/orders` 后直接展示票码。
- 门票创建订单成功后必须继续调用 `POST /api/bff/orders/{orderNo}/pay`，用返回的 `prepay.paymentParams` 拉起微信支付。
- 不再依赖 `prepay.paymentSkipped=true` 和 `TICKET_PAYMENT_BYPASSED`。
- 支付完成后再刷新 `GET /api/bff/orders/{orderNo}` 读取 `ticketVouchers`。

## 验证

- UAT 已确认旧行为问题：订单 `TKT202606181650427B5E300B` 走 `PAYMENT_BYPASSED`，未调用 pay-service 预支付，直接调用智游宝 `SEND_CODE_REQ` 成功。
- 待发布 `order-service,bff-service` 后复测：门票订单创建后应为待支付，调用 `/pay` 应进入 pay-service 并返回微信支付参数，未支付前不应产生智游宝发码记录。
