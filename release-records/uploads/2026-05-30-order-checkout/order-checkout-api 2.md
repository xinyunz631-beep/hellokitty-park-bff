# 订单下单链路接口说明

本文档给小程序前端和后端联调用。订单查询统一遵守 Redis -> PostgreSQL -> 回填 Redis；下单写接口完成后清理订单详情和订单列表缓存。

## 1. 小程序 BFF 接口

订单接口需要登录态：

```http
Authorization: Bearer <accessToken>
```

写接口还需要现有 BFF 签名头：

```text
X-Timestamp
X-Nonce
X-Body-Sha256
X-Signature
```

### 1.1 提交订单

```http
POST /api/bff/orders/submit
Content-Type: application/json
```

完整公网路径：

```text
https://hellokitty-uat.yoursite.xin/bff/api/bff/orders/submit
```

请求示例：

```json
{
  "sceneType": "TICKET",
  "memberLevel": "L1",
  "channel": "WECHAT",
  "paymentChannel": "WECHAT",
  "freightAmountCent": 0,
  "selectedCouponNos": [],
  "context": {
    "visitDate": "2026-06-01"
  },
  "contactName": "张三",
  "contactPhone": "13451896732",
  "remark": "测试下单",
  "createPayment": true,
  "items": [
    {
      "lineNo": "LINE_1",
      "itemId": "TICKET_ADULT",
      "itemType": "TICKET",
      "itemName": "成人票",
      "categoryId": "TICKET",
      "brandId": "",
      "unitPriceCent": 29900,
      "quantity": 1,
      "attributes": {
        "touristType": "ADULT"
      }
    }
  ]
}
```

返回 `data` 结构：

```json
{
  "order": {
    "orderNo": "ORD20260530123456abcdef1234",
    "sceneType": "TICKET",
    "orderStatus": "PENDING_PAYMENT",
    "paymentChannel": "WECHAT",
    "originalAmountCent": 29900,
    "freightAmountCent": 0,
    "discountAmountCent": 0,
    "freightDiscountCent": 0,
    "payableAmountCent": 29900,
    "quoteSnapshotNo": "QUOTE20260530123456xxxx",
    "promotionSnapshotNo": "PROMO20260530123456xxxx",
    "items": []
  },
  "promotionQuote": {},
  "promotionLock": {},
  "prepay": {
    "payNo": "PAY20260530123456xxxx",
    "orderNo": "ORD20260530123456abcdef1234",
    "channel": "WECHAT",
    "amountCent": 29900,
    "status": "PAYING",
    "paymentParams": {}
  }
}
```

链路说明：

1. BFF 使用当前登录用户 openId 作为 `userId`。
2. BFF 先调用 `promotion-service` `/api/promotion/quote` 进行促销试算。
3. BFF 生成订单号后调用 `promotion-service` `/api/promotion/lock` 锁定优惠。
4. BFF 调用 `order-service` `/api/order/orders` 写入订单和明细。
5. `createPayment` 不传或传 `true` 且应付金额大于 0 时，BFF 调用 `pay-service` `/api/pay/prepay` 创建预支付单；明确传 `false` 时只落订单，不创建预支付。

### 1.2 查询订单详情

```http
GET /api/bff/orders/{orderNo}
```

完整公网路径：

```text
https://hellokitty-uat.yoursite.xin/bff/api/bff/orders/ORD20260530123456abcdef1234
```

### 1.3 查询订单列表

```http
GET /api/bff/orders?sceneType=TICKET
```

完整公网路径：

```text
https://hellokitty-uat.yoursite.xin/bff/api/bff/orders?sceneType=TICKET
```

`sceneType` 支持：

```text
TICKET, MALL, DINING
```

## 2. 内部 order-service 接口

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/order/status` | 查询订单服务状态 |
| `POST` | `/api/order/orders` | BFF 编排后落订单 |
| `GET` | `/api/order/orders/{orderNo}?userId={userId}` | 查询订单详情 |
| `GET` | `/api/order/orders?userId={userId}&sceneType=TICKET` | 查询订单列表 |

`POST /api/order/orders` 是内部接口，不建议前端直接调用；它要求 BFF 已经完成促销试算和优惠锁定。

## 3. 数据表

| 表 | 说明 |
| --- | --- |
| `park_order` | 订单主表 |
| `park_order_item` | 订单明细表 |

SQL 存档：

```text
release-records/uploads/2026-05-30-order-checkout/order-checkout.sql
```

Flyway migration：

```text
hellokitty-park-order-service/src/main/resources/db/migration/V1__create_order_tables.sql
```

## 4. Redis Key

| Key | 说明 |
| --- | --- |
| `hellokitty:order:detail:{userId}:{orderNo}` | 订单详情缓存 |
| `hellokitty:order:list:{userId}:{sceneType}` | 用户订单列表缓存 |

## 5. 当前边界

- 已完成下单主链路：促销试算、优惠锁定、订单落库、预支付。
- 支付成功后的订单状态回写和促销核销后续应通过支付 MQ 消息继续接入 order-service。
- 库存扣减暂未接入第三方库存服务，当前先完成测试环境下单闭环。
