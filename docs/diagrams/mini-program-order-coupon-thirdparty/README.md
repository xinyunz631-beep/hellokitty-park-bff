# 小程序订单、券核销、深大智游宝外部页时序图

本目录基于 2026-06-08 当前 `uat` 分支代码梳理，覆盖：

- `01-mini-program-order-business.mmd`：小程序下单、促销、订单、支付、订单查询链路。
- `02-coupon-verification-business.mmd`：商米核销 App 登录、券码核销、记录查询链路。
- `03-shenda-zhiyoubao-external-page-interaction.mmd`：小程序外链页面配置读取，以及深大/智游宝三方代理交互。

导出图片：

- `01-mini-program-order-business.png`
- `01-mini-program-order-business.svg`
- `02-coupon-verification-business.png`
- `02-coupon-verification-business.svg`
- `03-shenda-zhiyoubao-external-page-interaction.png`
- `03-shenda-zhiyoubao-external-page-interaction.svg`

注意：

- 当前代码里 pay-service 会发布 `order.payment.paid`，但未发现 order-service 消费者。
- 当前代码里 promotion-service 有 `confirm/release`，但未发现支付成功后自动调用 `promotion.confirm` 的编排。
- 当前代码里 order-service/thirdparty-service 已提供深大和智游宝代理接口，但未发现小程序订单支付成功后自动深大确认或智游宝发码的履约编排。
