# Pay 模块支付集成说明

`hellokitty-park-pay-service` 已接入微信支付和支付宝支付的服务端预支付、支付回调和支付成功 MQ 通知骨架。

持久层使用 MyBatis-Plus：

- Entity: `com.example.hellokitty.pay.domain.PaymentRecord`
- Mapper: `com.example.hellokitty.pay.mapper.PaymentRecordMapper`
- JSONB 字段处理: `com.example.hellokitty.pay.mybatis.JsonbTypeHandler`

## 支付流水表

表结构由 Flyway 脚本维护：

```text
hellokitty-park-pay-service/src/main/resources/db/migration/V1__create_pay_payment_record.sql
```

核心表：`pay_payment_record`

| 字段 | 说明 |
| --- | --- |
| `pay_no` | 本系统支付流水号，也是微信/支付宝的 `out_trade_no` |
| `order_no` | 订单号 |
| `channel` | 支付渠道：`WECHAT`、`ALIPAY` |
| `amount_cent` | 支付金额，单位分 |
| `user_uuid` | 本系统会员 UUID |
| `channel_open_id` | 微信 openid 或支付宝 user_id/open_id |
| `payer_id` | 兼容字段，当前写入同 `channel_open_id` |
| `status` | 支付状态：`INIT`、`PAYING`、`PAID`、`FAILED`、`CLOSED` |
| `channel_trade_no` | 微信 `transaction_id` 或支付宝 `trade_no` |
| `channel_prepay_id` | 微信 `prepay_id` 等预支付标识 |
| `payment_params` | 小程序端拉起支付所需参数 |
| `request_payload` | 创建预支付单请求快照 |
| `callback_payload` | 支付渠道回调原始内容 |
| `paid_at` | 支付成功时间 |

## 接口

BFF 对小程序暴露：

```http
POST /api/bff/pay/prepay
```

pay 服务内部接口：

```http
POST /api/pay/prepay
GET /api/pay/payments/{payNo}
POST /api/pay/callback/wechat
POST /api/pay/callback/alipay
```

预支付请求示例：

```json
{
  "orderNo": "ORDER202604260001",
  "channel": "WECHAT",
  "amountCent": 9900,
  "subject": "HelloKitty 乐园门票",
  "description": "单日成人票",
  "userUuid": "MEMBER-UUID-001",
  "channelOpenId": "微信openid或支付宝user_id"
}
```

## MQ

支付成功回调幂等更新为 `PAID` 后，pay 服务发送订单 MQ。

主动查询支付状态接口如果从渠道查到已经支付，也会复用同一套幂等更新和 MQ 发送逻辑。

| 配置 | 默认值 |
| --- | --- |
| `ORDER_PAYMENT_EXCHANGE` | `hellokitty.order.exchange` |
| `ORDER_PAYMENT_PAID_ROUTING_KEY` | `order.payment.paid` |

消息体：

```json
{
  "payNo": "PAY202604261030001234567890ab",
  "orderNo": "ORDER202604260001",
  "channel": "WECHAT",
  "channelTradeNo": "4200000000000000000",
  "amountCent": 9900,
  "paidAt": "2026-04-26T10:30:00+08:00"
}
```

当前只负责发送，订单服务消费和业务处理后续再补。

## 生产配置

本地默认 `PAY_MOCK_ENABLED=true`，可不配置真实商户密钥先跑通流程。生产环境需要关闭 mock：

```bash
PAY_MOCK_ENABLED=false
WECHAT_PAY_APP_ID=微信小程序appId
WECHAT_PAY_MCH_ID=微信支付商户号
WECHAT_PAY_MERCHANT_SERIAL_NUMBER=商户证书序列号
WECHAT_PAY_PRIVATE_KEY_PATH=/secure/path/apiclient_key.pem
WECHAT_PAY_API_V3_KEY=微信支付APIv3密钥
WECHAT_PAY_NOTIFY_URL=https://api.example.com/api/pay/callback/wechat

ALIPAY_PAY_APP_ID=支付宝小程序appId
ALIPAY_PAY_PRIVATE_KEY=支付宝应用私钥
ALIPAY_PAY_PUBLIC_KEY=支付宝公钥
ALIPAY_PAY_NOTIFY_URL=https://api.example.com/api/pay/callback/alipay
```
