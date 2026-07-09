# 免费领券运行态按批次解析券模板

日期：2026-06-29

前端契约来源：`hkp-admin@75c7b00b23a8b319c7c39aaa178981e08c389414:docs/codex/admin-api-requirements/free-claim-activity.md`、`docs/codex/admin-api-requirements/mp-bff-requirements/free-claim-activity-bff-required-interfaces-2026-06-29.md`

## 变更摘要

| 影响端 | 变更 |
| --- | --- |
| 小程序 / hkp-mp | promotion 运行态活动卡在返回 `giftItems[]` 前按 `issueBatchId -> batchId -> giftObjectId` 解析发券批次，再从批次读取 `templateId/couponTemplateId/templateNo` 回填真实券模板 |
| 小程序 / hkp-mp | `giftItems[].claimedByCurrentMember/canClaim/cannotClaimReason` 改用批次绑定模板计算，避免用 `batch_*` 作为券模板查询导致历史已领状态失真 |
| 小程序 / hkp-mp | 旧兼容入口 `POST /api/bff/promotion/coupons/claim` 的 `activityId` 模式领取活动券时，按 `templateNo -> couponTemplateId -> templateId` 取券模板，并透传 `giftId/giftObjectId/issueBatchId/batchId/couponTemplateId` |

## 前端影响

- 小程序仍优先使用新活动中心接口 `/api/bff/activity-center/free-claim-activities/**`；旧 `/api/bff/promotion/coupons/claim` 的 `activityId` 模式仅作为兼容路径保留。
- 普通券子项 `giftObjectId` 继续表示发券批次 ID，前端不要改成模板 ID。
- 活动卡和详情中的 `giftItems[]` 会稳定带出 `giftId/issueBatchId/batchId/templateNo/couponTemplateId/claimedByCurrentMember/canClaim/cannotClaimReason`，前端可继续按这些字段渲染子券按钮状态。

## 鉴权和签名

- `GET /api/bff/activity-center/free-claim-activities` 和详情为登录接口：`Authorization: Bearer <accessToken>`，GET 不需要签名。
- `POST /api/bff/activity-center/free-claim-activities/{activityId}/claim` 为登录+签名接口：`Authorization` 加 `X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature`。
- 旧兼容 `POST /api/bff/promotion/coupons/claim` 仍为登录+签名接口；当前用户身份只来自 BFF 登录态，前端传 `memberNo/openId/externalUserId/phone/userId` 会被忽略。

## 验证

- 红灯确认：旧 promotion runtime 会用 `batch_family_center_001` 查询当前会员已领状态，导致 `claimedByCurrentMember=0/canClaim=true`；旧 BFF 兼容入口会把 `batch_family_center_001` 作为 `templateNo` 调底层领券。
- 本地验证：`promotion` 新增定向测试 `PromotionMarketingRuntimeControllerTest#claimActivityShouldResolveCouponBatchBeforeTemplateForGiftItems` 通过。
- 本地验证：`bff` 新增方法级测试 `BffPromotionControllerTest#claimActivityCouponsShouldUseTemplateFieldBeforeBatchGiftObjectId` 通过。
- 本地验证：`bff` 主代码 `-am -DskipTests compile` 通过；Maven surefire 仍被仓库既有过期 BFF 测试类阻断在 `testCompile`，本次对新增 BFF 测试使用单独 classpath 编译和反射 runner 验证。

## 发布

需要发布模块：`promotion`、`bff`。

不需要发布前端仓库；本记录仅供 hkp-mp 读取后端运行态事实。
