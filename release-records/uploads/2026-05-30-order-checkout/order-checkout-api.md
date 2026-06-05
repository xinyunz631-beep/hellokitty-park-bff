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

统一响应结构：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `success` | boolean | 是否成功 |
| `code` | string | 稳定业务码，成功为 `OK` |
| `message` | string | 响应信息，成功为 `success` |
| `data` | object | 业务数据，失败时为空 |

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

请求字段：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `sceneType` | string | 是 | 订单场景，支持 `TICKET`、`MALL`、`DINING` |
| `memberLevel` | string | 否 | 当前会员等级，参与促销试算并写入订单快照 |
| `channel` | string | 否 | 业务下单渠道，默认取登录平台，例如 `WECHAT` |
| `paymentChannel` | string | 否 | 支付渠道，默认 `WECHAT` |
| `freightAmountCent` | number | 是 | 运费金额，单位分，不能小于 0 |
| `selectedCouponNos` | string[] | 否 | 用户选择的优惠券编号列表 |
| `context` | object | 否 | 下单上下文，当前按字符串 Map 透传，例如 `visitDate` |
| `contactName` | string | 否 | 联系人姓名 |
| `contactPhone` | string | 否 | 联系人手机号 |
| `remark` | string | 否 | 订单备注 |
| `createPayment` | boolean | 否 | 是否创建预支付单；不传或 `true` 且应付金额大于 0 时创建 |
| `items` | object[] | 是 | 订单明细，不能为空 |

`items` 明细字段：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `lineNo` | string | 是 | 前端明细行号，同一订单内唯一 |
| `itemId` | string | 是 | 商品、票项或菜品 ID |
| `itemType` | string | 是 | 明细类型，支持 `TICKET`、`SKU`、`DISH` |
| `itemName` | string | 是 | 商品、票项或菜品名称 |
| `categoryId` | string | 否 | 类目 ID |
| `brandId` | string | 否 | 品牌 ID |
| `unitPriceCent` | number | 是 | 单价，单位分，必须大于 0 |
| `quantity` | number | 是 | 数量，必须大于 0 |
| `attributes` | object | 否 | 明细扩展属性，当前按字符串 Map 透传 |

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

返回字段：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `order` | object | 订单落库后的展示模型 |
| `promotionQuote` | object | 促销试算响应原文，用于前端核对优惠明细 |
| `promotionLock` | object | 促销锁定响应原文，包含锁定快照号 |
| `prepay` | object/null | 预支付单；`createPayment=false` 或应付金额为 0 时为空 |

`order` 字段：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `orderNo` | string | 订单号 |
| `userId` | string | 当前用户 ID，BFF 使用登录用户 `externalUserId` |
| `sceneType` | string | 订单场景：`TICKET`、`MALL`、`DINING` |
| `orderStatus` | string | 订单状态：`PENDING_PAYMENT`、`PAID`、`CANCELED`、`CLOSED` |
| `paymentChannel` | string | 支付渠道 |
| `channel` | string | 业务下单渠道 |
| `originalAmountCent` | number | 商品原始总金额，单位分 |
| `freightAmountCent` | number | 运费金额，单位分 |
| `discountAmountCent` | number | 商品优惠金额，单位分 |
| `freightDiscountCent` | number | 运费优惠金额，单位分 |
| `payableAmountCent` | number | 应付金额，单位分 |
| `quoteSnapshotNo` | string | 促销试算快照号 |
| `promotionSnapshotNo` | string | 促销锁定快照号 |
| `contactName` | string | 联系人姓名 |
| `contactPhone` | string | 联系人手机号 |
| `remark` | string | 订单备注 |
| `context` | object | 下单上下文 |
| `items` | object[] | 订单明细 |
| `createdAt` | string | 创建时间，ISO-8601 |
| `updatedAt` | string | 更新时间，ISO-8601 |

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

路径参数：

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `orderNo` | string | 是 | 订单号 |

返回 `data` 为 `order` 字段结构。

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

查询参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `sceneType` | string | 否 | `TICKET` | 订单场景，支持 `TICKET`、`MALL`、`DINING` |

返回 `data` 为订单数组，最多返回当前用户该场景最近 50 单，按 `createdAt` 倒序。

## 2. 内部 order-service 接口

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/order/status` | 查询订单服务状态 |
| `POST` | `/api/order/orders` | BFF 编排后落订单 |
| `GET` | `/api/order/orders/{orderNo}?userId={userId}` | 查询订单详情 |
| `GET` | `/api/order/orders?userId={userId}&sceneType=TICKET` | 查询订单列表 |

`POST /api/order/orders` 是内部接口，不建议前端直接调用；它要求 BFF 已经完成促销试算和优惠锁定。

### 2.1 POST /api/order/orders

内部落单请求使用 `OrderCreateRequest`，比 BFF 提交订单多出 BFF 编排后生成的字段：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `orderNo` | string | 是 | BFF 生成的订单号 |
| `userId` | string | 是 | 登录用户 ID |
| `platform` | string | 否 | 登录平台 |
| `appId` | string | 否 | 小程序或应用 appId |
| `externalUserId` | string | 否 | 第三方平台用户 ID |
| `sceneType` | string | 是 | 订单场景，支持 `TICKET`、`MALL`、`DINING` |
| `memberLevel` | string | 否 | 会员等级快照 |
| `channel` | string | 否 | 业务下单渠道，默认 `WECHAT` |
| `paymentChannel` | string | 否 | 支付渠道，默认 `WECHAT` |
| `items` | object[] | 是 | 订单明细 |
| `originalAmountCent` | number | 是 | 促销试算后的原始金额，单位分 |
| `freightAmountCent` | number | 是 | 运费金额，单位分 |
| `discountAmountCent` | number | 是 | 商品优惠金额，单位分 |
| `freightDiscountCent` | number | 是 | 运费优惠金额，单位分 |
| `payableAmountCent` | number | 是 | 应付金额，单位分 |
| `quoteSnapshotNo` | string | 否 | 促销试算快照号 |
| `promotionSnapshotNo` | string | 否 | 促销锁定快照号 |
| `selectedCouponNos` | string[] | 否 | 用户选择的优惠券编号列表 |
| `context` | object | 否 | 下单上下文 |
| `contactName` | string | 否 | 联系人姓名 |
| `contactPhone` | string | 否 | 联系人手机号 |
| `remark` | string | 否 | 订单备注 |

校验规则：

| 规则 | 错误码 |
| --- | --- |
| `orderNo`、`userId`、`sceneType`、明细必填字段不能为空 | `ORDER_PARAM_INVALID` 或参数校验错误 |
| `sceneType` 不在 `TICKET/MALL/DINING` 内 | `ORDER_SCENE_INVALID` |
| 明细金额合计不等于 `originalAmountCent` | `ORDER_AMOUNT_NOT_MATCH` |
| `orderNo` 重复 | `ORDER_DUPLICATED` |
| JSON 字段序列化失败 | `ORDER_JSON_FAILED` |

### 2.2 查询接口

| 接口 | 参数 | 返回 |
| --- | --- | --- |
| `GET /api/order/orders/{orderNo}` | `orderNo` 路径参数，`userId` 查询参数 | 单个 `OrderView` |
| `GET /api/order/orders` | `userId`、`sceneType` 查询参数 | `OrderView` 数组 |

订单不存在时返回 `ORDER_NOT_FOUND`。

## 3. 数据表

| 表 | 说明 |
| --- | --- |
| `park_order` | 订单主表，记录小程序门票、商城、餐饮订单的订单头信息 |
| `park_order_item` | 订单明细表，记录订单内票项、商品或餐饮 SKU 明细 |

### 3.1 park_order

| 字段 | 类型 | 必填 | 默认值 | 约束/索引 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGSERIAL` | 是 | 自增 | 主键 | 主键 ID |
| `order_no` | `VARCHAR(64)` | 是 | - | 唯一键 | 订单号，全局唯一，BFF 生成并贯穿订单、促销、支付链路 |
| `user_id` | `VARCHAR(128)` | 是 | - | `idx_park_order_user_scene_*` | 用户 ID，当前使用小程序 openId 或会员用户标识 |
| `platform` | `VARCHAR(32)` | 否 | - | - | 登录平台：`WECHAT`、`ALIPAY` 等 |
| `app_id` | `VARCHAR(64)` | 否 | - | - | 小程序或应用 appId |
| `external_user_id` | `VARCHAR(128)` | 否 | - | - | 第三方平台用户 ID，例如 openId/支付宝 userId |
| `scene_type` | `VARCHAR(32)` | 是 | - | `ck_park_order_scene` | 订单场景：`TICKET`、`MALL`、`DINING` |
| `order_status` | `VARCHAR(32)` | 是 | `PENDING_PAYMENT` | `ck_park_order_status` | 订单状态：待支付、已支付、已取消、已关闭 |
| `payment_channel` | `VARCHAR(32)` | 是 | `WECHAT` | - | 支付渠道：`WECHAT`、`ALIPAY` 等 |
| `channel` | `VARCHAR(32)` | 是 | `WECHAT` | - | 业务下单渠道：`WECHAT`、`ALIPAY`、`H5`、`ADMIN` 等 |
| `member_level` | `VARCHAR(32)` | 否 | - | - | 下单时会员等级快照 |
| `original_amount_cent` | `BIGINT` | 是 | `0` | `ck_park_order_amount` | 商品原始总金额，单位分，等于订单明细金额合计 |
| `freight_amount_cent` | `BIGINT` | 是 | `0` | `ck_park_order_amount` | 运费金额，单位分 |
| `discount_amount_cent` | `BIGINT` | 是 | `0` | `ck_park_order_amount` | 商品优惠金额，单位分 |
| `freight_discount_cent` | `BIGINT` | 是 | `0` | `ck_park_order_amount` | 运费优惠金额，单位分 |
| `payable_amount_cent` | `BIGINT` | 是 | `0` | `ck_park_order_amount` | 应付金额，单位分，原始金额加运费减优惠后金额 |
| `quote_snapshot_no` | `VARCHAR(64)` | 否 | - | - | 促销试算快照号 |
| `promotion_snapshot_no` | `VARCHAR(64)` | 否 | - | `idx_park_order_promotion_snapshot` | 促销锁定快照号 |
| `selected_coupon_nos` | `JSONB` | 否 | - | - | 用户选择的优惠券编号列表，JSON 数组 |
| `context_payload` | `JSONB` | 否 | - | - | 下单上下文扩展信息，JSON 对象，例如游玩日期、门店、业务来源等 |
| `contact_name` | `VARCHAR(64)` | 否 | - | - | 联系人姓名 |
| `contact_phone` | `VARCHAR(32)` | 否 | - | - | 联系人手机号 |
| `remark` | `VARCHAR(512)` | 否 | - | - | 用户订单备注 |
| `created_at` | `TIMESTAMPTZ` | 是 | `CURRENT_TIMESTAMP` | 列表排序 | 创建时间 |
| `updated_at` | `TIMESTAMPTZ` | 是 | `CURRENT_TIMESTAMP` | - | 最后更新时间 |
| `paid_at` | `TIMESTAMPTZ` | 否 | - | - | 支付成功时间 |
| `canceled_at` | `TIMESTAMPTZ` | 否 | - | - | 取消时间 |
| `deleted` | `BOOLEAN` | 是 | `FALSE` | 部分索引过滤条件 | 逻辑删除标记 |
| `version` | `INTEGER` | 是 | `0` | - | 乐观锁版本号 |

### 3.2 park_order_item

| 字段 | 类型 | 必填 | 默认值 | 约束/索引 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGSERIAL` | 是 | 自增 | 主键 | 主键 ID |
| `order_no` | `VARCHAR(64)` | 是 | - | 外键、`idx_park_order_item_order_no` | 订单号，关联 `park_order.order_no` |
| `line_no` | `VARCHAR(64)` | 是 | - | `uk_park_order_item_line` | 前端明细行号，同一订单内唯一 |
| `item_id` | `VARCHAR(128)` | 是 | - | - | 商品、票项或菜品 ID |
| `item_type` | `VARCHAR(32)` | 是 | - | - | 明细类型：`TICKET`、`SKU`、`DISH` |
| `item_name` | `VARCHAR(128)` | 是 | - | - | 商品、票项或菜品名称快照 |
| `category_id` | `VARCHAR(128)` | 否 | - | - | 类目 ID 快照 |
| `brand_id` | `VARCHAR(128)` | 否 | - | - | 品牌 ID 快照 |
| `unit_price_cent` | `BIGINT` | 是 | - | `ck_park_order_item_amount` | 单价，单位分，必须大于 0 |
| `quantity` | `INTEGER` | 是 | - | `ck_park_order_item_quantity` | 购买数量，必须大于 0 |
| `amount_cent` | `BIGINT` | 是 | - | `ck_park_order_item_amount` | 明细金额，单位分，单价乘数量 |
| `attributes` | `JSONB` | 否 | - | - | 明细扩展属性，JSON 对象，例如游客类型、规格、口味等 |
| `created_at` | `TIMESTAMPTZ` | 是 | `CURRENT_TIMESTAMP` | - | 创建时间 |

索引设计：

| 索引 | 表 | 字段 | 说明 |
| --- | --- | --- | --- |
| `idx_park_order_user_scene_status` | `park_order` | `user_id, scene_type, order_status, created_at DESC` | 用户按场景和状态查询订单 |
| `idx_park_order_user_scene_created` | `park_order` | `user_id, scene_type, created_at DESC, id DESC` | 用户订单列表倒序查询 |
| `idx_park_order_promotion_snapshot` | `park_order` | `promotion_snapshot_no` | 按促销锁定快照追踪订单 |
| `idx_park_order_item_order_no` | `park_order_item` | `order_no, id ASC` | 查询订单明细并保持写入顺序 |

SQL 存档：

```text
release-records/uploads/2026-05-30-order-checkout/order-checkout.sql
```

Flyway migration：

```text
hellokitty-park-order-service/src/main/resources/db/migration/V1__create_order_tables.sql
hellokitty-park-order-service/src/main/resources/db/migration/V2__complete_order_table_comments.sql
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
