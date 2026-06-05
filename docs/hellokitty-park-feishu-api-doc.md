# HelloKitty 乐园接口文档（飞书版）

> 本文档由 `docs/swagger/*.json` 中的 OpenAPI 描述生成，适合直接复制到飞书文档，或通过飞书 Markdown 导入能力转换。

## 1. 文档说明

| 项目 | 内容 |
| --- | --- |
| 生成时间 | 2026/5/19 00:04:49 |
| Markdown 兼容性 | 使用标题、表格、列表、代码块和 PNG 图片引用，不依赖 HTML |
| 金额单位 | 示例字段中 `amountCent`、`unitPriceCent`、`orderAmountCent` 使用分作为单位 |
| 外部入口建议 | 小程序/前端优先调用 BFF；业务服务接口主要用于内部联调 |
| 公网测试入口 | `https://hellokitty-uat.yoursite.xin` |

## 2. 服务地址

| 服务 | OpenAPI 标题 | UAT 地址 | 版本 |
| --- | --- | --- | --- |
| `hellokitty-park-bff-service` | HelloKitty 乐园 BFF API | `https://hellokitty-uat.yoursite.xin` | 0.1.0 |
| `hellokitty-park-promotion-service` | HelloKitty 乐园 Promotion API | `http://47.99.149.184:8082` | 0.1.0 |
| `hellokitty-park-pay-service` | HelloKitty 乐园 Pay API | `http://47.99.149.184:8084` | 0.1.0 |
| `hellokitty-park-admin-config-service` | HelloKitty 乐园 Admin Config API | `http://47.99.149.184:8086` | 0.1.0 |
| `hellokitty-park-xxl-job-service` | HelloKitty 乐园 XXL-JOB API | `http://47.99.149.184:8087` | 0.1.0 |

公网 HTTPS 入口：

| 用途 | 地址 |
| --- | --- |
| BFF 公网测试地址 | `https://hellokitty-uat.yoursite.xin` |
| 促销试算完整地址 | `https://hellokitty-uat.yoursite.xin/api/bff/promotion/quote` |

## 3. 公共调用约定

| 类型 | 约定 |
| --- | --- |
| Content-Type | `application/json` |
| 公网 HTTPS 域名 | 使用已备案域名 `https://hellokitty-uat.yoursite.xin`，无需 ngrok 额外请求头 |
| 登录接口 | `POST /api/bff/auth/mini-program/login` 不需要认证 |
| BFF 业务接口 | 通常需要登录态；高风险写接口按接口描述携带 `X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature` |
| 支付回调 | 微信、支付宝回调接口由支付渠道调用，返回内容以接口响应说明为准 |
| Trace | 建议调用方传递 `X-Trace-Id`，便于链路排查 |

## 4. 接口总览

| 序号 | 服务 | 方法 | 路径 | 接口名称 | 认证说明 |
| --- | --- | --- | --- | --- | --- |
| 1 | `hellokitty-park-bff-service` | POST | `/api/bff/auth/mini-program/login` | 小程序登录 | 无需认证 |
| 2 | `hellokitty-park-bff-service` | POST | `/api/bff/auth/refresh` | 刷新登录令牌 | 无需认证 |
| 3 | `hellokitty-park-bff-service` | POST | `/api/bff/auth/logout` | 登出 | 登录态接口 |
| 4 | `hellokitty-park-bff-service` | GET | `/api/bff/modules` | 查询模块状态 | BFF 对外接口，通常需登录态 |
| 5 | `hellokitty-park-bff-service` | GET | `/api/bff/admin-config/defaults` | 查询后台默认配置 | BFF 对外接口，通常需登录态 |
| 6 | `hellokitty-park-bff-service` | POST | `/api/bff/pay/prepay` | 创建预支付单 | JWT；写接口需 HMAC 签名 |
| 7 | `hellokitty-park-bff-service` | GET | `/api/bff/pay/payments/{payNo}` | 查询支付状态 | BFF 对外接口，通常需登录态 |
| 8 | `hellokitty-park-bff-service` | POST | `/api/bff/promotion/quote` | 促销试算 | JWT；写接口需 HMAC 签名 |
| 9 | `hellokitty-park-bff-service` | POST | `/api/bff/promotion/lock` | 锁定优惠 | BFF 对外接口，通常需登录态 |
| 10 | `hellokitty-park-bff-service` | POST | `/api/bff/promotion/confirm` | 核销优惠 | BFF 对外接口，通常需登录态 |
| 11 | `hellokitty-park-bff-service` | POST | `/api/bff/promotion/release` | 释放优惠 | BFF 对外接口，通常需登录态 |
| 12 | `hellokitty-park-bff-service` | GET | `/api/bff/promotion/coupons/available` | 查询可用优惠券 | BFF 对外接口，通常需登录态 |
| 13 | `hellokitty-park-bff-service` | POST | `/api/bff/xxl-job/holiday/sync` | 手动同步节假日 | JWT；写接口需 HMAC 签名 |
| 14 | `hellokitty-park-promotion-service` | GET | `/api/promotion/status` | 查询促销服务状态 | 内部服务接口 |
| 15 | `hellokitty-park-promotion-service` | POST | `/api/promotion/quote` | 促销试算 | 内部服务接口 |
| 16 | `hellokitty-park-promotion-service` | POST | `/api/promotion/lock` | 锁定优惠 | 内部服务接口 |
| 17 | `hellokitty-park-promotion-service` | POST | `/api/promotion/confirm` | 核销优惠 | 内部服务接口 |
| 18 | `hellokitty-park-promotion-service` | POST | `/api/promotion/release` | 释放优惠 | 内部服务接口 |
| 19 | `hellokitty-park-promotion-service` | GET | `/api/promotion/coupons/available` | 查询可用优惠券 | 内部服务接口 |
| 20 | `hellokitty-park-pay-service` | GET | `/api/pay/status` | 查询支付服务状态 | 内部服务接口 |
| 21 | `hellokitty-park-pay-service` | POST | `/api/pay/prepay` | 创建微信或支付宝预支付单 | 内部服务接口 |
| 22 | `hellokitty-park-pay-service` | GET | `/api/pay/payments/{payNo}` | 主动查询支付状态 | 内部服务接口 |
| 23 | `hellokitty-park-pay-service` | POST | `/api/pay/callback/wechat` | 微信支付成功回调 | 支付渠道回调 |
| 24 | `hellokitty-park-pay-service` | POST | `/api/pay/callback/alipay` | 支付宝支付成功回调 | 支付渠道回调 |
| 25 | `hellokitty-park-admin-config-service` | GET | `/api/admin-config/status` | 查询后台配置服务状态 | 内部服务接口 |
| 26 | `hellokitty-park-admin-config-service` | GET | `/api/admin-config/defaults` | 查询后台默认配置 | 内部服务接口 |
| 27 | `hellokitty-park-admin-config-service` | POST | `/api/admin-config/promotion/publish/incremental` | 增量发布促销配置 | 内部服务接口 |
| 28 | `hellokitty-park-xxl-job-service` | GET | `/api/xxl-job/status` | 查询调度服务状态 | 内部服务接口 |
| 29 | `hellokitty-park-xxl-job-service` | POST | `/api/xxl-job/holiday/sync` | 手动同步节假日 | 内部服务接口 |

## 5. 接口明细

### 5.1 HelloKitty 乐园 BFF API

| 项目 | 内容 |
| --- | --- |
| 服务名 | `hellokitty-park-bff-service` |
| Base URL | `https://hellokitty-uat.yoursite.xin` |
| OpenAPI 文件 | `docs/swagger/hellokitty-park-bff-service-openapi.json` |

#### POST /api/bff/auth/mini-program/login

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 小程序登录 |
| 请求方法 | `POST` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/auth/mini-program/login` |
| 标签 | 小程序认证接口 |
| 认证说明 | 无需认证 |

请求参数：

无路径或查询参数。

请求体：

- 是否必填：是
- Content-Type：`application/json`

请求示例：

```json
{
  "platform": "WECHAT",
  "code": "wx-login-code",
  "appId": "wx-app-id"
}
```

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回 accessToken、refreshToken 和 signSecret |

#### POST /api/bff/auth/refresh

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 刷新登录令牌 |
| 请求方法 | `POST` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/auth/refresh` |
| 标签 | 小程序认证接口 |
| 认证说明 | 无需认证 |

请求参数：

无路径或查询参数。

请求体：

- 是否必填：是
- Content-Type：`application/json`

请求示例：

```json
{
  "refreshToken": "refresh-token"
}
```

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回新的 accessToken、refreshToken 和 signSecret |

#### POST /api/bff/auth/logout

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 登出 |
| 请求方法 | `POST` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/auth/logout` |
| 标签 | 小程序认证接口 |
| 认证说明 | 登录态接口 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 登出成功 |

#### GET /api/bff/modules

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询模块状态 |
| 请求方法 | `GET` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/modules` |
| 标签 | BFF 聚合接口 |
| 认证说明 | BFF 对外接口，通常需登录态 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回 BFF 聚合后的模块状态 |

#### GET /api/bff/admin-config/defaults

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询后台默认配置 |
| 请求方法 | `GET` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/admin-config/defaults` |
| 标签 | BFF 聚合接口 |
| 认证说明 | BFF 对外接口，通常需登录态 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回后台配置服务默认配置 |

#### POST /api/bff/pay/prepay

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 创建预支付单 |
| 请求方法 | `POST` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/pay/prepay` |
| 标签 | BFF 支付接口 |
| 认证说明 | JWT；写接口需 HMAC 签名 |
| 业务说明 | 需要 JWT；高风险写接口需要 X-Timestamp、X-Nonce、X-Body-Sha256、X-Signature。 |

请求参数：

无路径或查询参数。

请求体：

- 是否必填：是
- Content-Type：`application/json`

请求示例：

```json
{
  "orderNo": "ORDER202604260001",
  "channel": "WECHAT",
  "amountCent": 9900,
  "subject": "HelloKitty 乐园门票",
  "userUuid": "MEMBER-UUID-001",
  "channelOpenId": "openid-or-user-id"
}
```

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回小程序拉起支付参数 |

#### GET /api/bff/pay/payments/{payNo}

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询支付状态 |
| 请求方法 | `GET` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/pay/payments/{payNo}` |
| 标签 | BFF 支付接口 |
| 认证说明 | BFF 对外接口，通常需登录态 |

请求参数：

| 参数名 | 位置 | 必填 | 类型 | 说明 |
| --- | --- | --- | --- | --- |
| payNo | path | 是 | string | - |

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回支付状态；pay 服务会主动查询渠道并同步本地流水 |

#### POST /api/bff/promotion/quote

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 促销试算 |
| 请求方法 | `POST` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/promotion/quote` |
| 标签 | BFF 促销接口 |
| 认证说明 | JWT；写接口需 HMAC 签名 |
| 业务说明 | 需要 JWT；高风险写接口需要 X-Timestamp、X-Nonce、X-Body-Sha256、X-Signature。 |

请求参数：

无路径或查询参数。

请求体：

- 是否必填：是
- Content-Type：`application/json`

请求示例：

```json
{
  "sceneType": "TICKET",
  "userId": "USER10001",
  "memberLevel": "VIP",
  "channel": "WECHAT",
  "freightAmountCent": 0,
  "items": [
    {
      "lineNo": "L1",
      "itemId": "TICKET_ADULT",
      "itemType": "TICKET",
      "itemName": "成人票",
      "categoryId": "ADULT_TICKET",
      "unitPriceCent": 19900,
      "quantity": 1
    }
  ],
  "selectedCouponNos": []
}
```

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回最优优惠方案 |

#### POST /api/bff/promotion/lock

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 锁定优惠 |
| 请求方法 | `POST` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/promotion/lock` |
| 标签 | BFF 促销接口 |
| 认证说明 | BFF 对外接口，通常需登录态 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回 promotionSnapshotNo |

#### POST /api/bff/promotion/confirm

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 核销优惠 |
| 请求方法 | `POST` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/promotion/confirm` |
| 标签 | BFF 促销接口 |
| 认证说明 | BFF 对外接口，通常需登录态 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回 USED 状态 |

#### POST /api/bff/promotion/release

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 释放优惠 |
| 请求方法 | `POST` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/promotion/release` |
| 标签 | BFF 促销接口 |
| 认证说明 | BFF 对外接口，通常需登录态 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回 RELEASED 状态 |

#### GET /api/bff/promotion/coupons/available

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询可用优惠券 |
| 请求方法 | `GET` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/promotion/coupons/available` |
| 标签 | BFF 促销接口 |
| 认证说明 | BFF 对外接口，通常需登录态 |

请求参数：

| 参数名 | 位置 | 必填 | 类型 | 说明 |
| --- | --- | --- | --- | --- |
| sceneType | query | 是 | string | - |
| userId | query | 是 | string | - |
| orderAmountCent | query | 否 | integer / int64 / default: 0 | - |

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回可用券列表 |

#### POST /api/bff/xxl-job/holiday/sync

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 手动同步节假日 |
| 请求方法 | `POST` |
| 请求地址 | `https://hellokitty-uat.yoursite.xin/api/bff/xxl-job/holiday/sync` |
| 标签 | BFF 调度任务接口 |
| 认证说明 | JWT；写接口需 HMAC 签名 |
| 业务说明 | BFF 校验 JWT 和请求签名后，转发到 xxl-job 服务同步节假日并刷新 Redis。 |

请求参数：

| 参数名 | 位置 | 必填 | 类型 | 说明 |
| --- | --- | --- | --- | --- |
| years | query | 否 | string | 为空时同步当前年和下一年；支持 2026、2026,2027、2026-2028。 |

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回调度服务同步结果 |

### 5.2 HelloKitty 乐园 Promotion API

| 项目 | 内容 |
| --- | --- |
| 服务名 | `hellokitty-park-promotion-service` |
| Base URL | `http://47.99.149.184:8082` |
| OpenAPI 文件 | `docs/swagger/hellokitty-park-promotion-service-openapi.json` |

#### GET /api/promotion/status

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询促销服务状态 |
| 请求方法 | `GET` |
| 请求地址 | `http://47.99.149.184:8082/api/promotion/status` |
| 标签 | Promotion 促销接口 |
| 认证说明 | 内部服务接口 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回模块状态 |

#### POST /api/promotion/quote

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 促销试算 |
| 请求方法 | `POST` |
| 请求地址 | `http://47.99.149.184:8082/api/promotion/quote` |
| 标签 | Promotion 促销接口 |
| 认证说明 | 内部服务接口 |
| 业务说明 | 根据 sceneType 对门票、商城、餐饮统一计算自动优惠和优惠券最优组合。 |

请求参数：

无路径或查询参数。

请求体：

- 是否必填：是
- Content-Type：`application/json`

乐园门票试算：

```json
{
  "sceneType": "TICKET",
  "userId": "USER10001",
  "memberLevel": "VIP",
  "channel": "WECHAT",
  "freightAmountCent": 0,
  "items": [
    {
      "lineNo": "L1",
      "itemId": "TICKET_ADULT",
      "itemType": "TICKET",
      "itemName": "成人票",
      "categoryId": "ADULT_TICKET",
      "unitPriceCent": 19900,
      "quantity": 1,
      "attributes": {
        "visitDate": "2026-05-01"
      }
    },
    {
      "lineNo": "L2",
      "itemId": "TICKET_CHILD",
      "itemType": "TICKET",
      "itemName": "儿童票",
      "categoryId": "CHILD_TICKET",
      "unitPriceCent": 9900,
      "quantity": 1,
      "attributes": {
        "visitDate": "2026-05-01"
      }
    }
  ],
  "selectedCouponNos": [],
  "context": {
    "visitDate": "2026-05-01"
  }
}
```

乐园商城试算：

```json
{
  "sceneType": "MALL",
  "userId": "USER10001",
  "memberLevel": "VIP",
  "channel": "WECHAT",
  "freightAmountCent": 1200,
  "items": [
    {
      "lineNo": "L1",
      "itemId": "SKU_KITTY_BAG",
      "itemType": "SKU",
      "itemName": "HelloKitty 双肩包",
      "categoryId": "BAG",
      "brandId": "HELLOKITTY",
      "unitPriceCent": 15900,
      "quantity": 1
    }
  ],
  "selectedCouponNos": [],
  "context": {
    "province": "Shanghai"
  }
}
```

园区餐饮试算：

```json
{
  "sceneType": "DINING",
  "userId": "USER10001",
  "memberLevel": "NORMAL",
  "channel": "WECHAT",
  "freightAmountCent": 600,
  "items": [
    {
      "lineNo": "L1",
      "itemId": "DISH_BURGER",
      "itemType": "DISH",
      "itemName": "主题汉堡",
      "categoryId": "MAIN",
      "unitPriceCent": 6800,
      "quantity": 1
    },
    {
      "lineNo": "L2",
      "itemId": "DISH_DRINK",
      "itemType": "DISH",
      "itemName": "草莓饮品",
      "categoryId": "DRINK",
      "unitPriceCent": 2800,
      "quantity": 1
    }
  ],
  "selectedCouponNos": [],
  "context": {
    "deliveryType": "DELIVERY"
  }
}
```

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回最优优惠方案、优惠分摊、可用券和 quoteSnapshotNo |

#### POST /api/promotion/lock

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 锁定优惠 |
| 请求方法 | `POST` |
| 请求地址 | `http://47.99.149.184:8082/api/promotion/lock` |
| 标签 | Promotion 促销接口 |
| 认证说明 | 内部服务接口 |

请求参数：

无路径或查询参数。

请求体：

- 是否必填：是
- Content-Type：`application/json`

请求示例：

```json
{
  "quoteSnapshotNo": "QUOTE202604271200001234567890",
  "orderNo": "ORDER202604270001"
}
```

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回 promotionSnapshotNo |

#### POST /api/promotion/confirm

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 核销优惠 |
| 请求方法 | `POST` |
| 请求地址 | `http://47.99.149.184:8082/api/promotion/confirm` |
| 标签 | Promotion 促销接口 |
| 认证说明 | 内部服务接口 |

请求参数：

无路径或查询参数。

请求体：

- 是否必填：是
- Content-Type：`application/json`

请求示例：

```json
{
  "promotionSnapshotNo": "PROMO202604271200001234567890",
  "orderNo": "ORDER202604270001",
  "payNo": "PAY202604270001"
}
```

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回 USED 快照状态 |

#### POST /api/promotion/release

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 释放优惠 |
| 请求方法 | `POST` |
| 请求地址 | `http://47.99.149.184:8082/api/promotion/release` |
| 标签 | Promotion 促销接口 |
| 认证说明 | 内部服务接口 |

请求参数：

无路径或查询参数。

请求体：

- 是否必填：是
- Content-Type：`application/json`

请求示例：

```json
{
  "promotionSnapshotNo": "PROMO202604271200001234567890",
  "orderNo": "ORDER202604270001",
  "reason": "支付超时"
}
```

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回 RELEASED 快照状态 |

#### GET /api/promotion/coupons/available

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询可用优惠券 |
| 请求方法 | `GET` |
| 请求地址 | `http://47.99.149.184:8082/api/promotion/coupons/available` |
| 标签 | Promotion 促销接口 |
| 认证说明 | 内部服务接口 |

请求参数：

| 参数名 | 位置 | 必填 | 类型 | 说明 |
| --- | --- | --- | --- | --- |
| sceneType | query | 是 | string / enum: TICKET, MALL, DINING | - |
| userId | query | 是 | string | - |
| orderAmountCent | query | 否 | integer / int64 / default: 0 | - |

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回当前场景下用户可用券列表 |

### 5.3 HelloKitty 乐园 Pay API

| 项目 | 内容 |
| --- | --- |
| 服务名 | `hellokitty-park-pay-service` |
| Base URL | `http://47.99.149.184:8084` |
| OpenAPI 文件 | `docs/swagger/hellokitty-park-pay-service-openapi.json` |

#### GET /api/pay/status

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询支付服务状态 |
| 请求方法 | `GET` |
| 请求地址 | `http://47.99.149.184:8084/api/pay/status` |
| 标签 | 支付服务 |
| 认证说明 | 内部服务接口 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回模块状态 |

#### POST /api/pay/prepay

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 创建微信或支付宝预支付单 |
| 请求方法 | `POST` |
| 请求地址 | `http://47.99.149.184:8084/api/pay/prepay` |
| 标签 | 支付服务 |
| 认证说明 | 内部服务接口 |

请求参数：

无路径或查询参数。

请求体：

- 是否必填：是
- Content-Type：`application/json`

请求示例：

```json
{
  "orderNo": "ORDER202604260001",
  "channel": "WECHAT",
  "amountCent": 9900,
  "subject": "HelloKitty 乐园门票",
  "description": "单日成人票",
  "userUuid": "MEMBER-UUID-001",
  "channelOpenId": "openid-or-user-id"
}
```

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回 payNo、状态和小程序拉起支付参数 |

#### GET /api/pay/payments/{payNo}

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 主动查询支付状态 |
| 请求方法 | `GET` |
| 请求地址 | `http://47.99.149.184:8084/api/pay/payments/{payNo}` |
| 标签 | 支付服务 |
| 认证说明 | 内部服务接口 |

请求参数：

| 参数名 | 位置 | 必填 | 类型 | 说明 |
| --- | --- | --- | --- | --- |
| payNo | path | 是 | string | - |

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回支付状态，必要时同步渠道已支付结果并发送订单 MQ |

#### POST /api/pay/callback/wechat

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 微信支付成功回调 |
| 请求方法 | `POST` |
| 请求地址 | `http://47.99.149.184:8084/api/pay/callback/wechat` |
| 标签 | 支付回调 |
| 认证说明 | 支付渠道回调 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回微信要求的 SUCCESS 响应 |

#### POST /api/pay/callback/alipay

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 支付宝支付成功回调 |
| 请求方法 | `POST` |
| 请求地址 | `http://47.99.149.184:8084/api/pay/callback/alipay` |
| 标签 | 支付回调 |
| 认证说明 | 支付渠道回调 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回支付宝要求的 success 文本 |

### 5.4 HelloKitty 乐园 Admin Config API

| 项目 | 内容 |
| --- | --- |
| 服务名 | `hellokitty-park-admin-config-service` |
| Base URL | `http://47.99.149.184:8086` |
| OpenAPI 文件 | `docs/swagger/hellokitty-park-admin-config-service-openapi.json` |

#### GET /api/admin-config/status

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询后台配置服务状态 |
| 请求方法 | `GET` |
| 请求地址 | `http://47.99.149.184:8086/api/admin-config/status` |
| 标签 | Admin Config 后台配置接口 |
| 认证说明 | 内部服务接口 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回模块状态 |

#### GET /api/admin-config/defaults

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询后台默认配置 |
| 请求方法 | `GET` |
| 请求地址 | `http://47.99.149.184:8086/api/admin-config/defaults` |
| 标签 | Admin Config 后台配置接口 |
| 认证说明 | 内部服务接口 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回默认配置 |

#### POST /api/admin-config/promotion/publish/incremental

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 增量发布促销配置 |
| 请求方法 | `POST` |
| 请求地址 | `http://47.99.149.184:8086/api/admin-config/promotion/publish/incremental` |
| 标签 | 后台促销配置发布 |
| 认证说明 | 内部服务接口 |
| 业务说明 | 控制台保存促销活动、优惠券模板或节假日配置后调用，服务写入发布流水并同步 Redis 增量事件。 |

请求参数：

无路径或查询参数。

请求体：

- 是否必填：是
- Content-Type：`application/json`

发布节假日促销可用配置：

```json
{
  "publishType": "HOLIDAY",
  "changeType": "UPSERT",
  "sceneType": "DINING",
  "targetNo": "HOLIDAY_DINING_20260505",
  "syncVersion": 202604270001,
  "payload": {
    "holidayDate": "2026-05-05",
    "holidayName": "餐饮促销黑名单日",
    "holidayType": "BLACKOUT_DAY",
    "promotionAvailable": false
  },
  "publishedBy": "admin"
}
```

发布促销活动配置：

```json
{
  "publishType": "ACTIVITY",
  "changeType": "UPSERT",
  "sceneType": "MALL",
  "targetNo": "ACT_MALL_ORDER_200_30",
  "payload": {
    "activityNo": "ACT_MALL_ORDER_200_30",
    "activityName": "乐园商城满200减30",
    "holidayAvailable": true,
    "priority": 80
  },
  "publishedBy": "admin"
}
```

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回发布流水号、Redis key 和增量版本号 |

### 5.5 HelloKitty 乐园 XXL-JOB API

| 项目 | 内容 |
| --- | --- |
| 服务名 | `hellokitty-park-xxl-job-service` |
| Base URL | `http://47.99.149.184:8087` |
| OpenAPI 文件 | `docs/swagger/hellokitty-park-xxl-job-service-openapi.json` |

#### GET /api/xxl-job/status

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询调度服务状态 |
| 请求方法 | `GET` |
| 请求地址 | `http://47.99.149.184:8087/api/xxl-job/status` |
| 标签 | XXL-JOB 调度接口 |
| 认证说明 | 内部服务接口 |

请求参数：

无路径或查询参数。

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回模块状态 |

#### POST /api/xxl-job/holiday/sync

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 手动同步节假日 |
| 请求方法 | `POST` |
| 请求地址 | `http://47.99.149.184:8087/api/xxl-job/holiday/sync` |
| 标签 | XXL-JOB 调度接口 |
| 认证说明 | 内部服务接口 |
| 业务说明 | 同步指定年份节假日到 promotion_holiday_calendar，并刷新 Redis 缓存。 |

请求参数：

| 参数名 | 位置 | 必填 | 类型 | 说明 |
| --- | --- | --- | --- | --- |
| years | query | 否 | string | 为空时同步当前年和下一年；支持 2026、2026,2027、2026-2028。 |

请求体：

无请求体。

响应说明：

| HTTP 状态码 | 说明 |
| --- | --- |
| 200 | 返回同步年份、拉取数量、入库数量和缓存刷新数量 |

## 6. 相关时序图

### 6.1 小程序登录安全时序图

![小程序登录安全时序图](images/bff-mini-program-login-security-sequence.png)

### 6.2 小程序 Token 刷新与登出时序图

![小程序 Token 刷新与登出时序图](images/bff-mini-program-token-refresh-logout-sequence.png)

### 6.3 后台促销增量发布时序图

![后台促销增量发布时序图](images/promotion-admin-incremental-publish-sequence.png)

### 6.4 促销通用引擎时序图

![促销通用引擎时序图](images/promotion-common-engine-sequence.png)

### 6.5 优惠券核销时序图

![优惠券核销时序图](images/promotion-coupon-confirm-sequence.png)

### 6.6 餐饮优惠时序图

![餐饮优惠时序图](images/promotion-dining-discount-sequence.png)

### 6.7 优惠互斥与最优解时序图

![优惠互斥与最优解时序图](images/promotion-discount-optimizer-mutual-exclusion-sequence.png)

### 6.8 商城优惠时序图

![商城优惠时序图](images/promotion-ecommerce-discount-sequence.png)

### 6.9 乐园商城优惠时序图

![乐园商城优惠时序图](images/promotion-park-mall-discount-sequence.png)

### 6.10 促销快照生命周期时序图

![促销快照生命周期时序图](images/promotion-snapshot-lifecycle-sequence.png)

### 6.11 门票优惠时序图

![门票优惠时序图](images/promotion-ticket-discount-sequence.png)

## 7. 常用测试环境入口

| 系统 | 地址 | 账号 | 密码 |
| --- | --- | --- | --- |
| Nacos 控制台 | `http://47.99.149.184:18848` | `nacos` | `nacos` |
| RabbitMQ 管理台 | `http://47.99.149.184:15672` | `hellokitty` | `hellokitty` |
| XXL-JOB 执行器 | `http://47.99.149.184:8087` | - | - |
| Thirdparty 服务 | `http://47.99.149.184:8089` | - | - |
| XXL-JOB 后台 | `https://hellokitty-uat.yoursite.xin/xxl-job-admin/` | `admin` | `123456` |
| BFF 主入口 | `https://hellokitty-uat.yoursite.xin` | - | - |

XXL-JOB Admin 由 Nginx 通过 `/xxl-job-admin/` 反代到 UAT 本机 `18088`。

## 8. 附录：Swagger 原文件

- `docs/swagger/hellokitty-park-bff-service-openapi.json`
- `docs/swagger/hellokitty-park-promotion-service-openapi.json`
- `docs/swagger/hellokitty-park-pay-service-openapi.json`
- `docs/swagger/hellokitty-park-admin-config-service-openapi.json`
- `docs/swagger/hellokitty-park-xxl-job-service-openapi.json`

## 9. 飞书转换建议

1. 飞书文档中新建空白文档。
2. 直接复制本文全文粘贴，或使用飞书支持的 Markdown 导入能力。
3. 图片位于 `docs/images`，导入或复制到飞书后检查图片是否成功显示。
