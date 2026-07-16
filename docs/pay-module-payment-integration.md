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

## 支付操作明细表

每次预支付拉起、渠道回调、主动支付订单查询都会追加写入明细表：

```text
hellokitty-park-pay-service/src/main/resources/db/migration/V2__create_pay_payment_operation_log.sql
```

核心表：`pay_payment_operation_log`

| 字段 | 说明 |
| --- | --- |
| `pay_no` | 本系统支付流水号，允许为空以记录解析失败的未知回调 |
| `order_no` | 订单号 |
| `channel` | 支付渠道：`WECHAT`、`ALIPAY` |
| `operation_type` | 操作类型：`PREPAY`、`CALLBACK`、`QUERY` |
| `operation_status` | 操作结果：`SUCCESS`、`FAILED`、`IGNORED` |
| `payment_status` | 本次操作后的支付状态 |
| `channel_trade_no` | 微信 `transaction_id` 或支付宝 `trade_no` |
| `amount_cent` | 本次操作关联金额，单位分 |
| `request_payload` | 本次操作请求快照或回调原始内容 |
| `response_payload` | 渠道响应、解析结果、本地处理结果或错误摘要 |
| `error_code` | 业务异常码或异常类型 |
| `error_message` | 错误信息 |
| `duration_ms` | 本次操作耗时 |

留痕使用独立事务写入；即使预支付调用失败导致主支付流程回滚，也会保留失败操作记录，便于排查支付拉起、回调验签/解析、主动查询链路。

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

# 商户使用“微信支付公钥”验签时配置；PUBLIC_KEY 和 PUBLIC_KEY_PATH 二选一。
WECHAT_PAY_PUBLIC_KEY_PATH=/secure/path/wechatpay_public_key.pem
WECHAT_PAY_PUBLIC_KEY_ID=PUB_KEY_ID_微信支付公钥ID

# 场景商户覆盖。门票 TICKET 默认商户号为 1483212702，也可以显式配置：
WECHAT_PAY_TICKET_MCH_ID=1483212702
WECHAT_PAY_TICKET_APP_ID=门票支付使用的小程序appId，不配则继承WECHAT_PAY_APP_ID
WECHAT_PAY_TICKET_MERCHANT_SERIAL_NUMBER=门票商户证书序列号，不配则继承默认微信证书序列号
WECHAT_PAY_TICKET_PRIVATE_KEY_PATH=/secure/path/ticket_apiclient_key.pem
WECHAT_PAY_TICKET_PRIVATE_KEY=门票商户API私钥内容，和PRIVATE_KEY_PATH二选一
WECHAT_PAY_TICKET_API_V3_KEY=门票商户APIv3密钥，不配则继承默认APIv3密钥
WECHAT_PAY_TICKET_NOTIFY_URL=https://api.example.com/api/pay/callback/wechat

ALIPAY_PAY_APP_ID=支付宝小程序appId
ALIPAY_PAY_PRIVATE_KEY=支付宝应用私钥
ALIPAY_PAY_PUBLIC_KEY=支付宝公钥
ALIPAY_PAY_NOTIFY_URL=https://api.example.com/api/pay/callback/alipay
```

多商户场景可在 Nacos 中独立覆盖。下单、支付查询、退款、退款查询都会按照原支付流水的
`sceneType` 选择同一套商户配置，避免酒店退款回退到默认商户：

```yaml
hellokitty:
  pay:
    scenes:
      HOTEL:
        mch-id: "酒店商户号"
        merchant-serial-number: "酒店商户API证书序列号"
        private-key: "酒店商户API私钥内容"
        public-key: "微信支付公钥内容"
        public-key-id: "PUB_KEY_ID_微信支付公钥ID"
        api-v3-key: "酒店商户APIv3密钥"
```

当 `public-key/public-key-path` 与 `public-key-id` 同时存在时，支付服务使用微信支付公钥模式；
否则继续使用原有的微信支付平台证书自动更新模式。
