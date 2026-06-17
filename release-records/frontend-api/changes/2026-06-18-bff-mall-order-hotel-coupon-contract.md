# 小程序商城、订单详情、酒店房型和退券契约补齐

## 背景

- 前端接口仓库 `hkp-admin` / `hkp-mp` 最新文档要求小程序商城页、券/K 币、订单详情和酒店选房继续补后端闭环。
- 已同步前端最新提交：`hkp-admin@50aeb0f docs(coupon): 更新小程序券BFF最新缺口`、`hkp-mp@16173d4 fix(coupon): 适配可用券目标过滤参数`。
- 本次后端只补真实接口和兼容路径，不新增 mock 数据。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `GET /api/bff/mall/home` | 新增商城首页聚合接口，返回后台真实分类、推荐位、商品和赠品规则 |
| `GET /api/bff/mall/categories` | 新增小程序商城分类接口 |
| `GET /api/bff/mall/products` | 新增小程序商城商品列表，支持 `keyword/categoryId/recommendationId/couponId/sort/page/current/size/pageSize` |
| `GET /api/bff/mall/products/{spuId}` | 新增小程序商城商品详情，未发布、下架或未开放小程序渠道返回业务错误 |
| `GET /api/bff/mall/recommendations` | 新增小程序商城推荐位接口 |
| `GET /api/bff/mall/gifts/available` | 新增小程序可用赠品规则接口 |
| `GET /api/bff/orders/{orderNo}/detail` | 新增订单详情兼容别名，响应与 `/api/bff/orders/{orderNo}` 一致 |
| `GET /api/bff/hotels/{hotelId}/rooms` | `checkInDate/checkOutDate` 会透传到 admin-config，并按房态可售库存过滤价规 |
| `POST /api/bff/promotion/coupons/refund-return` | 新增可选 `couponNos/refundAmountCent/refundType/idempotencyKey`，支持按券号精确返还 |
| `POST /api/bff/promotion/quote` | quote 阶段从 `items` 和 `context` 推导商品/SKU/酒店/票务目标 ID 与业务日期，校验 `selectedCouponNos` 是否适用于当前订单 |
| `POST /api/bff/orders/confirm` | 统一订单确认通过 promotion quote 复用同一目标规则，防止只在页面 `available` 查询阶段过滤 |
| `GET /api/bff/member/kcoin/balance` | 响应移除当前用户标识字段 `memberNo/memberId/openId/externalUserId/phone` |

## 规则

- 商城 BFF 仅返回后台 `publishStatus=published`、商品 `saleStatus=onSale` 且 `channels` 包含 `miniProgram` 的真实数据。
- 商城首页中的 `banners` 和 `quickEntries` 暂无独立后台数据源时返回空数组，不造假数据。
- 退券返还只更新仍为 `USED` 的券；同一个请求重复提交不会把已经返还的券再次改状态。
- 订单 confirm/促销 quote 会从 `itemId/categoryId/brandId` 和 `attributes/context` 中的 `productCode/spuId/skuId/roomTypeId/ratePlanId/hotelId/ticketProductCode` 等字段归并目标 ID，再交给已有 `target_scope=ITEM/SKU` 过滤规则；整单券不受影响。
- 当前用户身份仍由 BFF 登录态推导，前端不得传 `memberNo/openId/externalUserId/phone/userId` 作为当前用户条件。

## 发布/验证

- 本地 `admin-config,promotion,bff` compile 已通过。
- 代码提交：`ad09fb4 feat(bff): 补齐小程序商城和券目标校验`。
- 已推送 `origin/uat` 并通过服务器侧 Jenkins job shell fallback 发布 `admin-config,promotion,bff`。
- 服务器侧 Maven 构建成功，`admin-config`、`promotion`、`bff` 重启后 health 均为 `UP`。
- 外部 BFF health：`GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 200 UP，traceId=`d9372c00ac184d148a60f8b4201fb804`。
- 匿名访问新增/变更接口均返回 `401 AUTH_TOKEN_MISSING`，鉴权边界正常：`/api/bff/mall/home` traceId=`f8fd0a94ce15429992e0caa1e2057bad`，`/api/bff/mall/products` traceId=`edd4728f321d475ab8fce8deeba02791`，`/api/bff/orders/TKT_TEST/detail` traceId=`e7172617bf1d4805b65a9a1aafb74a70`，`/api/bff/hotels/HOTEL_TEST/rooms` traceId=`e4e53767c9ba4f1d93a01f2d008cd318`，`/api/bff/promotion/quote` traceId=`10136d047ee541f1843d28866f357943`。
- 运行态 OpenAPI 已包含 `/api/bff/mall/home`、`/api/bff/mall/products`、`/api/bff/orders/{orderNo}/detail`、`/api/bff/promotion/quote`、`/api/bff/hotels/{hotelId}/rooms`。
