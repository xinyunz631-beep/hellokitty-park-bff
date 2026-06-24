# 小程序会员券资产和领券闭环

## 基本信息

- 日期：2026-06-13
- 分支：`uat`
- 提交：`0a33cfe`
- 发布环境：UAT 已发布
- 影响端：小程序
- 变更类型：新增接口 / 行为变更 / 鉴权约束 / 错误码新增

## 变更摘要

BFF 新增当前登录用户的会员券资产、可领取券包、领券、兑换和退款退券接口；当前用户身份统一由 BFF token/session 推导，前端不得传 `memberNo/openId/phone/externalUserId/userId` 作为当前用户身份。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/member/coupons` | 不存在 | 查询当前 token 用户券资产，支持 `sceneType?`、`status?` | 我的卡券页可接入；只传过滤条件 |
| GET | `/api/bff/member/coupon-packages` | 不存在 | 查询当前 token 用户可领取券包，支持 `sceneType?` | 领券中心可接入；只传过滤条件 |
| POST | `/api/bff/promotion/coupons/claim` | 不存在 | 按 `templateNo` 领取 promotion 券模板 | 写接口需签名；请求体只传 `templateNo` |
| POST | `/api/bff/promotion/coupons/exchange` | 不存在 | 按真实 `exchangeCode` 兑换优惠券 | 写接口需签名；无真实兑换码时展示业务错误 |
| GET | `/api/bff/promotion/coupons/available` | 已存在 | 继续按当前 token 用户查询，支持 promotion `ALL` 平台券参与场景试算 | 前端不变 |
| POST | `/api/bff/promotion/lock` | 已存在 | BFF 移除顶层前端身份字段后注入当前用户 | 前端不传身份字段 |
| POST | `/api/bff/promotion/confirm` | 已存在 | BFF 移除顶层前端身份字段后注入当前用户 | 前端不传身份字段 |
| POST | `/api/bff/promotion/release` | 已存在 | BFF 移除顶层前端身份字段后注入当前用户 | 前端不传身份字段 |
| POST | `/api/bff/promotion/coupons/refund-return` | 不存在 | 退款成功后按当前 token 用户和 `orderNo` 退回已核销券 | 写接口需签名；通常由后端订单/售后链路调用，前端调试时只传业务字段 |

## 请求变化

- 新增字段：
  - `templateNo`：领券接口必填，promotion 券模板编号。
  - `exchangeCode`：兑换接口必填，真实兑换码。
  - `orderNo`、`refundNo`、`reason`：退款退券接口业务字段。
- 删除字段：无。
- 必填变化：新写接口均不接受当前用户身份字段。
- Header/鉴权变化：
  - `GET /api/bff/member/coupons`、`GET /api/bff/member/coupon-packages`：登录，无签名。
  - `POST /api/bff/promotion/coupons/claim`、`exchange`、`refund-return`：登录+签名。

## 响应变化

- 新增字段：
  - `PromotionMemberCouponsResponse.coupons[]`：券实例视图，含 `couponNo/templateNo/couponName/sceneType/couponType/thresholdAmountCent/discountAmountCent/status/reason/issuedAt/validStartAt/validEndAt/lockedAt/usedAt`。
  - `PromotionMemberCouponsResponse.statusCounts`：各券状态数量。
  - `PromotionCouponPackagesResponse.packages[]`：可领取券包视图。
  - `PromotionCouponClaimResponse.coupon`：领取或兑换成功后的券实例。
  - `PromotionCouponRefundReturnResponse.returnedCouponNos`：本次退回券号列表。
- 删除字段：不返回当前用户身份标识。
- 业务码/错误码：
  - `PROMOTION_COUPON_NOT_CLAIMABLE`：券模板不可领取。
  - `PROMOTION_COUPON_CLAIM_LIMIT_REACHED`：达到单用户领取上限。
  - `PROMOTION_COUPON_STOCK_EMPTY`：库存不足。
  - `PROMOTION_COUPON_EXCHANGE_NOT_AVAILABLE`：兑换码不存在、已使用或已过期。
  - `PROMOTION_COUPON_REAL_SOURCE_REQUIRED`：运行在 mock promotion 数据源时拒绝领券/兑换。
- 数据行为：
  - 会员券资产读取 `promotion_member_coupon` 和 `promotion_coupon_template`。
  - 可领取券包由 promotion 券模板同源生成；本次不接 admin-config worker。
  - 兑换依赖 promotion-service `promotion_coupon_exchange_code` 真实兑换码表，不 mock 成功。

## 前端改造

- 是否需要改造：需要，若小程序要展示我的券、领券中心或兑换入口。
- 改造点：
  - 我的卡券页接 `GET /api/bff/member/coupons`。
  - 领券中心接 `GET /api/bff/member/coupon-packages` 和 `POST /api/bff/promotion/coupons/claim`。
  - 兑换入口接 `POST /api/bff/promotion/coupons/exchange`。
  - 不要提交或保存当前用户身份字段。
- 兼容策略：
  - 旧 `/api/bff/promotion/coupons/available`、`lock`、`confirm`、`release` 继续保留。
  - 当前独立券包编排未接 admin-config worker；前端先按 promotion 模板生成的单模板券包展示。

## 验证记录

- 环境：本地
- 请求：
  - `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-promotion-service,hellokitty-park-bff-service -am compile`
  - `~/.local/bin/mvn -q -Dcode.quality.skip=true -pl hellokitty-park-promotion-service -Dtest=PromotionServiceTest test`
  - `~/.local/bin/mvn -q -Dcode.quality.skip=true -pl hellokitty-park-bff-service -Dtest=InternalApiBlockFilterTest test`
- 结果：通过
- 环境：UAT
- 发布：服务器侧 Jenkins job shell fallback 已发布 `admin-config`、`promotion`、`bff`，三个服务 health 均为 `UP`。
- OpenAPI：UAT 运行时已包含 `/api/bff/member/coupons`、`/api/bff/member/coupon-packages`、`/api/bff/promotion/coupons/claim`、`/api/bff/promotion/coupons/exchange`、`/api/bff/promotion/coupons/refund-return`、`/api/bff/promotion/coupons/available`、`/api/bff/promotion/lock`、`/api/bff/promotion/confirm`、`/api/bff/promotion/release`。
- 鉴权：匿名 `GET /api/bff/member/coupons` 返回 `401 AUTH_TOKEN_MISSING`；匿名 `POST /api/bff/promotion/coupons/claim` 返回 `401 AUTH_TOKEN_MISSING`。
- 公开路由回归：匿名 `POST /api/bff/auth/refresh` 携带无效 refresh token 返回 `400 AUTH_REFRESH_TOKEN_INVALID`，证明公开路由未被误拦截。
