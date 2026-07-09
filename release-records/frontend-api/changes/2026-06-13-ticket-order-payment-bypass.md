# 小程序门票订单跳过支付直连智游宝出票

日期：2026-06-13

## 影响范围

- 小程序统一创建订单：`POST /api/bff/orders`
- 小程序订单支付：`POST /api/bff/orders/{orderNo}/pay`
- 小程序订单详情：`GET /api/bff/orders/{orderNo}`
- 订单服务智游宝出票链路

## 变更内容

- `TICKET` 场景创建订单后，后端不再等待微信支付成功消息，直接生成内部 `BYPASS_<orderNo>` 支付流水。
- 订单服务直接确认库存锁和优惠锁，然后调用智游宝发码，成功后订单进入 `WAIT_USE`。
- 创建订单响应里的 `order.ticketVouchers` 会尽量返回智游宝票码和二维码字段；如果发码响应没有二维码，后端会尝试调用智游宝二维码查询补齐。
- 如果小程序创建订单后仍调用 `/api/bff/orders/{orderNo}/pay`，当订单已经是门票可用态时，BFF 不再调 pay-service，而是返回：
  - `prepay.paymentSkipped=true`
  - `prepay.reason=TICKET_PAYMENT_BYPASSED`
- 智游宝出票失败且订单为免支付单时，后端释放库存和优惠锁，订单关闭，不再调用 pay-service 退款。

## 前端影响

- 门票下单页可以只调用 `POST /api/bff/orders` 完成下单和出票。
- 创建订单成功后优先读取响应：
  - `order.orderStatus=WAIT_USE`
  - `order.ticketVouchers[].codeImage`
  - `order.ticketVouchers[].qrImage`
  - `order.ticketVouchers[].qrCodeUrl`
  - `order.ticketVouchers[].ticketCode`
  - `order.ticketVouchers[].voucherCode`
- 如果旧流程仍调用 `/pay`，看到 `prepay.paymentSkipped=true` 时直接展示订单和票码，不要拉起微信支付。

## 验证

- 本地已通过：`~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-order-service,hellokitty-park-bff-service -am compile`。
- UAT 需发布 `order-service`、`bff-service`、`thirdparty-service` 后，用真实小程序 token 创建门票订单复测智游宝出票和 `ticketVouchers` 二维码。
