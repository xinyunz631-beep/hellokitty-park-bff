# 管理端发券并推送微信订阅消息

- 日期：2026-10-23
- 分支：`uat`
- 发布环境：待 UAT 发布
- 影响端：后端管理平台、hkp-admin
- 变更类型：新增接口 / 幂等 / 部分失败语义
- 影响模块：`admin-config`、`thirdparty`

## 变更摘要

新增管理端组合接口：按真实 CRM `memberNo` 发放一张普通会员券，再向该会员当前绑定的微信小程序身份发送 `coupon-issued` 订阅消息。接口不接受调用方传入手机号或 OpenID。

## 涉及接口

| 方法 | Path | 请求 | 响应 |
| --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/member-coupon-assets/{memberNo}/grant-and-notify` | `couponTemplateId`, `idempotencyKey`, `data`, `page?`, `miniprogramState?`, `lang?`, `operator?`, `remark?` | `ApiResponse<GrantAndNotifyMemberCouponResponse>` |
| POST（内部） | `/api/thirdparty/miniprogram/subscribe-messages/coupon-issued/preflight` | `{ appId, data }` | `ApiResponse<{ ready, templateKey }>` |
| POST（内部） | `/api/thirdparty/miniprogram/subscribe-messages/coupon-issued/send` | `{ appId, openId, data, page?, miniprogramState?, lang?, idempotencyKey }` | `ApiResponse<{ accepted, errcode, errmsg, msgid, replayed }>` |

## 请求和鉴权

- 管理端接口默认沿用 `/api/admin-config/**` 现有后台 Bearer Token 鉴权和限流。为本次重新发布后的单次联调，仅精确 POST 路径 `/api/admin-config/marketing/member-coupon-assets/LEGACY_LP00388278/grant-and-notify` 可无 Bearer Token 调用；不使用通配白名单。
- 匿名请求仅接受 `memberNo=LEGACY_LP00388278`、`couponTemplateId=5260818757605224`、`idempotencyKey=HKP-MKT-20261024-TEST-01`，并精确校验 `thing1=单人门票5折券`、`amount2=5折`、`thing4=仅限单张工作日成人票可用`。其他会员、券模板、幂等键或消息文案会被服务端拒绝。已登录后台请求仍走 JWT 鉴权。
- `memberNo` 是唯一用户定位字段；服务端从启用中的 `crm_member_profile` 解析 `platform/app_id/external_user_id`，只允许微信身份。
- `couponTemplateId` 使用优惠券模板编号。单次只发 1 张券。
- `idempotencyKey` 必填，最多 160 个字符。相同 key、相同请求参数重放时复用已有券和消息回执；相同 key 携带不同请求参数返回 `ADMIN_MARKETING_COUPON_NOTIFICATION_IDEMPOTENCY_CONFLICT`。
- `coupon-issued` 对应官方微信模板 ID：`H0eITDitKIaBfCCbO3CnIWm7iqDtTwAg1SS_S-wf2oc`；该 ID 属于 thirdparty-service 的 Nacos allowlist 配置，不作为管理端请求参数。
- `data` 为微信模板字段键到 `{ "value": "..." }` 的映射，最多 20 项：`thing1` 为券名“单人门票5折券”；`amount2` 为优惠券金额文案“5折”（券模板 `discountRate=5`）；`time3` 为优惠券截止时间，取实际发券实例 `valid_end_at`（领取后 31 天动态计算）；`thing4` 为温馨提示/适用说明“仅限单张工作日成人票可用”；`time6` 为获取时间，取实际发券时间 `issued_at`。请求可省略 `time3/time6` 或传占位值；服务端发券后会从实际券实例读取这两个时间并覆盖再发送，调用方不需要猜截止时间，也不能写死某个日期。
- 模板字段允许列表和必填字段由 thirdparty-service 的 Nacos `coupon-issued` allowlist 校验；调用方不要传密钥。
- `lang?` 仅允许 `zh_CN`、`zh_TW` 或 `en`，与微信订阅消息接口约定一致。
- 首次发券前调用只读 preflight 校验 AppID、模板配置和消息字段；预检不通过时不发券。

## 响应和失败语义

`GrantAndNotifyMemberCouponResponse` 包含 `idempotencyKey/memberNo/couponTemplateId/couponTaskNo/couponNos/couponStatus/messageStatus/messageId/messageErrorCode/messageErrorMessage`。

- `couponStatus=ISSUED` 表示会员券已落库；`FAILED` 表示未成功发券且不会尝试推送消息。
- `messageStatus=SENT` 表示微信已受理；`FAILED/IN_PROGRESS/UNKNOWN` 表示消息拒绝、处理中或发送回执不确定。
- 发券和消息不能跨数据库与微信事务。微信调用失败时不会回滚已发券，接口返回 `couponStatus=ISSUED` 与实际 `messageStatus`，不把部分成功伪装成整体回滚。
- 组合操作台账以 `idempotencyKey` 唯一约束保护发券；收到微信 UNKNOWN/处理中后，同 key 重放不会重新发券，thirdparty 用同一幂等键查询/复用原通知结果，不自动二次发送。
- 用户是否已在小程序同意该订阅模板由微信侧决定；preflight 只能验证配置和字段，真实调用仍可能因用户未授权而被拒绝。

## 前端动作

- hkp-admin 可调用此接口并展示独立的发券状态与订阅消息状态。
- 要执行实际发送，需先在 thirdparty-service Nacos 配置 `coupon-issued` 的微信模板 ID、AppID allowlist、模板字段 allowlist/required fields；用户还需完成该模板的订阅授权。
- 截图中的 `5260818757605224` 在生产是“单人门票5折券”的已发布、启用券模板号；组合接口请求中作为 `couponTemplateId`，不能把它当作发放后的会员券实例码。

## 验证记录

- 静态核对：生产模板 `5260818757605224` 在后台营销模板与 promotion 模板中均启用。
- 本地编译：`mvn -pl hellokitty-park-admin-config-service,hellokitty-park-thirdparty-service -am -DskipTests compile` 通过。
- `git diff --check` 通过；未运行测试。
- 真实微信发送和真实发券：本次未执行。
