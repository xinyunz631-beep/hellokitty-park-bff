# 2026-06-24 BFF 订单支付幂等与晚到支付恢复

## 背景

- UAT 小程序订单可能出现已完成微信支付，但订单仍停留在待支付/超时关闭的情况。
- 同一订单重复发起支付时，新的预支付流水会覆盖订单 `payNo`，后续支付成功消息与订单当前 `payNo` 不一致，前端查询也容易看到未支付流水。
- 支付成功 MQ 若在订单超时关闭后才被订单服务消费，会持续抛“订单状态不允许确认支付”并重投。

## 调整

- `pay-service` `/api/pay/prepay` 对同订单、同金额、同渠道、同用户的 `PAYING/PAID` 流水做幂等复用，不再重复创建新的预支付单。
- `order-service` `paymentStarted` 对同 `payNo` 的 `PAYING` 订单幂等返回；不同 `payNo` 不再允许覆盖。
- `order-service` 支付成功落单时使用支付成功消息中的真实 `payNo` 覆盖订单，避免保留旧流水。
- 支付成功消息遇到退款中/已退款订单时按幂等处理并 ACK，不再持续重投。
- 支付成功时间早于订单超时关闭时间时，允许恢复确认订单并继续履约；该场景下促销快照如已被超时释放，不再回滚支付确认。

## 影响接口

- `POST /api/bff/orders/{orderNo}/pay`
- `POST /api/pay/prepay`
- 支付成功 MQ：`order.payment.paid`

## 验证

- `mvn -q -DskipTests -pl hellokitty-park-pay-service,hellokitty-park-order-service -am compile`
- `mvn -q -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest,OrderLifecycleMapperXmlTest -Dsurefire.failIfNoSpecifiedTests=false test`
