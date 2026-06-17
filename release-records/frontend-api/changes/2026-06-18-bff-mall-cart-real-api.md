# 小程序商城购物车真实 BFF 接口

- 日期：2026-06-18
- 影响端：小程序、hkp-mp
- 类型：新增接口 / 去 mock 兜底 / 登录用户态购物车

## 背景

前端最新 `hkp-mp` 仍在 `src/pkg-mall/services/cart.ts` 使用本地缓存和 mock 数据维护购物车。后台商城商品、SKU、库存和配送字段已经有真实来源，因此 BFF 补齐 `/api/bff/mall/cart/**`，让小程序可以把购物车从本地草稿切到后端真实登录态。

## 接口

| 方法 | Path | 鉴权 | 请求 | 响应 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/mall/cart` | 登录 | 无 | `CartData` |
| GET | `/api/bff/mall/cart/count` | 登录 | 无 | `{ "totalQuantity": 0 }` |
| POST | `/api/bff/mall/cart/items` | 登录+签名 | `{ "productId": "...", "spuId": "...", "skuId": "...", "skuText": "...", "quantity": 1, "checked": true }` | `CartData` |
| PATCH | `/api/bff/mall/cart/items/{itemId}` | 登录+签名 | `{ "quantity": 2, "checked": true }` | `CartData` |
| DELETE | `/api/bff/mall/cart/items/{itemId}` | 登录+签名 | path `itemId` | `CartData` |

## 响应字段

`CartData`：

- `groups`：商户分组列表。
- `recommendProducts`：购物车推荐商品，来自后台已发布、在售、小程序可见的商城商品。
- `totalAmount`：已勾选商品合计金额，单位元。
- `totalAmountCent`：已勾选商品合计金额，单位分。
- `totalQuantity`：购物车总件数。

`groups[].items[]` 对齐小程序 `MallCartItem`，并补充价格和库存精度字段：

- `id`：购物车项 ID，用于 PATCH/DELETE。
- `productId`、`skuId`、`title`、`subtitle`、`image`、`price`、`priceCent`、`marketPrice`、`marketPriceCent`。
- `quantity`、`checked`、`skuText`、`merchantName`、`promotionTags`、`giftText`。
- `canRefund`、`canAfterSale`、`shippingRule`、`stock`。

## 前端影响

- 小程序可以把 `fetchCartData`、`fetchMallCartCount`、`addMallCartItem` 和购物车页数量/勾选/删除操作切到真实 BFF。
- GET 接口只需要 `Authorization`；POST/PATCH/DELETE 仍需要 BFF 写接口签名头。
- 前端不得传用户标识；BFF 从 token 登录态推导用户，并按用户维度保存 Redis 购物车。
- 下单前仍需调用 `POST /api/bff/orders/confirm`，订单服务会重新校验价格、库存和优惠，不信任购物车快照价格。

## 错误码

| 错误码 | 含义 |
| --- | --- |
| `BFF_MALL_CART_PRODUCT_REQUIRED` | 加购缺少商品 ID |
| `BFF_MALL_PRODUCT_NOT_AVAILABLE` | 商品未发布、未在售或未开放小程序渠道 |
| `BFF_MALL_SKU_NOT_AVAILABLE` | SKU 不存在、下架或不可售 |
| `BFF_MALL_CART_STOCK_NOT_ENOUGH` | 库存不足 |
| `BFF_MALL_CART_ITEM_NOT_FOUND` | 购物车项不存在 |
| `BFF_MALL_CART_STORE_UNAVAILABLE` | Redis 购物车存储不可用 |

## 验证

- 本地执行 `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-bff-service -am compile` 通过。
- 已提交 `1b3ae92 feat(bff): 补齐商城购物车接口` 并推送 `uat`。
- 已通过服务器侧 Jenkins job shell fallback 发布 `bff` 模块；构建 `hellokitty-park-bff-service.jar` 成功，BFF 进程重启后为 `RUNNING`。
- UAT `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 `200`，`status=UP`，traceId=`fbb4f132995043e4bf90aadd8e2db0a0`。
- UAT OpenAPI 已包含：
  - `/api/bff/mall/cart`：`GET`
  - `/api/bff/mall/cart/count`：`GET`
  - `/api/bff/mall/cart/items`：`POST`
  - `/api/bff/mall/cart/items/{itemId}`：`PATCH/DELETE`
- 匿名访问保护验证：
  - `GET /api/bff/mall/cart` 返回 `401 AUTH_TOKEN_MISSING`，traceId=`6febc14f2d8644fc8a4d20bccb4ad73a`。
  - `GET /api/bff/mall/cart/count` 返回 `401 AUTH_TOKEN_MISSING`，traceId=`6de4dfd2bba343d194700e401abbb52d`。
  - `POST /api/bff/mall/cart/items` 返回 `401 AUTH_TOKEN_MISSING`，traceId=`4b6f7b066eab4f2aa48a955524940608`。
