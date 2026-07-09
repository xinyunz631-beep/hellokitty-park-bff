# 免费领券活动按批次解析券模板

日期：2026-06-29

前端契约来源：`hkp-admin@75c7b00b23a8b319c7c39aaa178981e08c389414:docs/codex/admin-api-requirements/free-claim-activity.md`、`docs/codex/admin-api-requirements/mp-bff-requirements/free-claim-activity-bff-required-interfaces-2026-06-29.md`

## 变更摘要

| 影响端 | 变更 |
| --- | --- |
| 后端管理平台 / hkp-admin | `POST /api/admin-config/activity-center/free-claim-activities/{activityId}/publish-check` 不再把普通券子项 `giftItems[].giftObjectId=batchId` 当券模板校验；后端按 `issueBatchId -> batchId -> giftObjectId` 解析发券批次，再读取批次绑定的 `templateId/couponTemplateId/templateNo` 校验券模板 |
| 后端管理平台 / hkp-admin | `PATCH /api/admin-config/activity-center/free-claim-activities/{activityId}/operation` 的 `publish/resume` 会先执行同一套批次和模板检查；失败返回 `ADMIN_ACTIVITY_CENTER_FREE_CLAIM_PUBLISH_CHECK_FAILED`，错误文案区分发券批次和券模板 |
| 小程序 / hkp-mp | `POST /api/bff/activity-center/free-claim-activities/{activityId}/claim` 领取时优先使用 `templateNo -> couponTemplateId -> templateId` 作为底层券模板号；`giftObjectId` 仍保留为发券批次 ID，不再优先传给 `/api/bff/promotion/coupons/claim` 当模板号 |
| 小程序 / hkp-mp | 领取 payload 和 `claimedGiftItems[]/failedGiftItems[]` 补齐 `giftObjectId/issueBatchId/batchId/couponTemplateId/templateNo/giftId`，后台可按活动、子项、批次和模板回查 |

## 前端影响

- 管理端普通券子项继续提交 `giftObjectId=batchId`、`issueBatchId/batchId=batchId`、`couponTemplateId/templateNo=批次绑定模板 ID`，不要改成把 `giftObjectId` 传模板 ID。
- 小程序领取活动子券时继续传 `claimMode=singleGift` 和 `giftId`；BFF 会使用子项中的模板字段领取，同时保留批次字段。
- 若批次不存在、批次未启用/未上架、库存不足、未开放小程序渠道、批次未绑定模板、模板不存在或请求冗余模板与批次绑定模板不一致，管理端发布检查会返回 blocker。

## 鉴权和签名

- 管理端接口由 admin gateway/console 权限层鉴权，不使用小程序 JWT。
- 小程序 `GET /api/bff/activity-center/free-claim-activities`、详情和 `my-records` 为登录接口：`Authorization: Bearer <accessToken>`，GET 不需要签名。
- 小程序 `POST /api/bff/activity-center/free-claim-activities/{activityId}/claim` 为登录+签名接口：`Authorization` 加 `X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature`。

## 验证

- 红灯确认：旧实现会把 `giftObjectId=batch_family_center_001` 当 `COUPON_TEMPLATE` 查询，发布检查返回 `优惠券模板 batch_family_center_001 不存在或不可用`；BFF 领取会把批次号作为 `templateNo`，导致领取成功结果为空。
- 本地验证：`admin-config` 和 `bff` 主代码 `-am -DskipTests compile` 通过。
- 本地定向方法级测试通过：
  - `FreeClaimActivityCenterControllerTest#publishCheckShouldResolveCouponBatchBeforeCouponTemplate`
  - `BffFreeClaimActivityControllerTest#claimShouldUseCurrentUserAndIgnoreFrontendIdentityFields`
  - `BffFreeClaimActivityControllerTest#claimSingleGiftShouldIssueOnlySelectedGiftOnceAndReturnStructuredResult`
  - `BffFreeClaimActivityControllerTest#claimShouldUseResolvedCouponTemplateWhenGiftObjectIdIsCouponBatch`
- Maven surefire 定向测试仍被仓库既有过期测试引用阻断在 `testCompile`，阻断类包括旧 `AdminConfigClient`、`CouponVerificationService`、`InternalMiniProgramTicketController` 等；本次用单独 classpath 编译并通过反射 runner 执行目标测试方法。

## 发布

需要发布模块：`admin-config`、`bff`。

不需要发布前端仓库；本记录仅供 hkp-admin 和 hkp-mp 读取后端契约事实。
