# 会员退出后非会员下单隔离

- 日期：2026-07-03
- 影响端：小程序、hkp-mp、后端管理平台、hkp-admin
- 影响接口：`/api/bff/auth/member/status`、`/api/bff/orders/confirm`、`/api/bff/orders`、`/api/bff/orders/submit`、`/api/bff/promotion/quote`、`/api/bff/member/coupons`、`/api/bff/member/coupon-packages`、`/api/bff/promotion/coupons/available`、`/api/bff/promotion/coupons/claim`、`/api/bff/activity-center/free-claim-activities/**`、`GET /api/admin-config/orders`、`GET /api/admin-config/orders/{identity}`
- 类型：行为修复 / 错误码补充 / 无新增路径

## 背景

小程序退出会员后，后端仍可能通过相同 `openId` 找回 CRM 会员档案。这样前端本地已退出会员，但重新进入下单和领券链路时仍可能带出会员等级、会员券或会员手机号，后台订单详情也会把非会员下单误判为会员下单。

## 行为变更

- BFF 会员退出时记录当前 `platform/appId/openId` 的会员退出态；重新授权手机号成功后清除该退出态。
- `/api/bff/auth/member/status` 在退出态下返回未登录会员状态，不再透出会员档案。
- 下单确认、下单创建和统一下单不再信任前端传入的 `memberLevel`：
  - 已重新授权手机号且有有效 CRM 会员档案时，订单上下文写入 `memberCheckout=true`、`memberIdentitySource=MEMBER_AUTHORIZED`，会员等级取服务端 CRM 档案。
  - 已退出会员、无会员档案或无绑定手机号时，订单上下文写入 `memberCheckout=false`，清空 `memberLevel` 和 `selectedCouponNos`。
- 促销试算在退出态下会剥离 `memberLevel/selectedCouponNos/couponNos` 等会员权益字段，并写入 `context.memberCheckout=false`；promotion-service 对该标识不再返回会员可用券，也不应用前端残留券号。
- 我的券、可用券、券包和免费领券活动在退出态下返回空列表；领券、兑换和活动领取写操作返回 `BFF_MEMBER_LOGGED_OUT`。
- 后台订单列表和详情只在 `park_order.context_payload.memberCheckout=true` 时关联 CRM 会员档案；非会员下单的 `memberNo/memberName/memberPhone` 为空，`contactName/contactPhone` 继续读取订单联系人快照。

## 前端影响

- 前端不需要新增路径或新增请求字段。
- 退出会员后，前端即使残留旧 `memberLevel` 或旧券号，后端也会在试算和下单时清掉。
- 领券写操作可能收到 `BFF_MEMBER_LOGGED_OUT`，应提示用户重新授权手机号后再领取。
- 管理端看到 `memberPhone` 为空但 `contactPhone` 有值时，表示这是非会员下单或下单时未处于会员授权态。

## 验证

- `MiniProgramAuthServiceTest,BffOrderControllerTest,BffPromotionControllerTest,BffFreeClaimActivityControllerTest,BffMemberCouponControllerTest` 通过。
- `PromotionServiceTest` 通过。
- `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-bff-service,hellokitty-park-admin-config-service,hellokitty-park-promotion-service -am compile` 通过。
- BFF Java 业务 SQL 扫描无新增内联 SQL。
- `OrderAdminMapper.xml` 已断言订单详情会员关联包含 `context_payload ->> 'memberCheckout' = 'true'` 条件。
- `OrderAdminMapperXmlTest` 定向执行仍被 admin-config 既有 `testCompile` 缺类阻断，阻断类包括 `ShendaBillClient`、`CouponVerificationService`、`InternalMiniProgramTicketController` 和两个已不存在的安全配置测试方法，与本次改动无关。
- 待发布模块：`bff`、`promotion`、`admin-config`。
