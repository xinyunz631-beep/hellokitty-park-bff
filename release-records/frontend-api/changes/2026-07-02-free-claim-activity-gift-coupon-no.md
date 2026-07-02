# 免费领券已领子券券号回传

## 契约来源

- 前端来源：`hkp-admin@origin/feature/admin-business-platform 4a2d205dd579187335cc09764980a558ac724e2f`
- 契约文件：`docs/codex/admin-api-requirements/mp-bff-requirements/free-claim-activity-gift-coupon-no-2026-07-02.md`
- 状态：后端已按契约补齐；不新增路径，不新增前端入参。

## 后端变更

| 范围 | 变更 |
| --- | --- |
| promotion 发券 | `PromotionCouponClaimRequest` 补充 `giftId/giftObjectId/issueBatchId/batchId`，免费领券子项发券时把子项身份和批次身份写入同源 CRM 券实例 `extra_payload` |
| promotion runtime | `/api/promotion/runtime/mini-program/marketing/claim-activities` 和详情接口在 `giftItems[]` 中按当前登录会员、活动、券模板、可用批次或 gift 身份回填已领券实例 |
| promotion runtime | 已领子项新增 `couponNo`、`couponNos[]`、`couponInstances[]`；未领子项不返回券号 |
| 小程序 BFF | `/api/bff/activity-center/free-claim-activities` 和详情继续只从登录态注入当前会员，透传 promotion 返回的 gift 级券号字段，并保留 `claimedByCurrentMember` 数字语义 |

## 响应字段

受影响接口：

- `GET /api/bff/activity-center/free-claim-activities`
- `GET /api/bff/activity-center/free-claim-activities/{activityId}`
- 内部 promotion：`GET /api/promotion/runtime/mini-program/marketing/claim-activities`
- 内部 promotion：`GET /api/promotion/runtime/mini-program/marketing/claim-activities/{activityId}`

`giftItems[]` 中已领子项新增字段：

| 字段 | 说明 |
| --- | --- |
| `couponNo` | 当前登录会员在该子项已领券实例的首个券号，可用于跳转券详情 |
| `couponNos[]` | 当前登录会员在该子项已领券号列表 |
| `couponInstances[]` | 当前登录会员在该子项已领券实例摘要，字段含 `couponNo/couponTemplateId/templateNo/batchId/issueBatchId/couponStatus/status/claimAt/expiredAt/giftId` |

## 前端影响

- 小程序免费领券卡片和详情页可直接读取 `giftItems[].couponNo` 或 `giftItems[].couponNos[0]` 跳转到对应券详情。
- 未领取子项不会返回 `couponNo/couponNos/couponInstances`，不能用空字段推断其它会员领取记录。
- 当前会员身份仍只来自 BFF 登录态，前端传 `memberNo/openId/externalUserId/phone/userId` 不参与状态计算。

## 验证

- 先补 `PromotionMarketingRuntimeControllerTest` 断言，修复前定向测试失败，失败点为 `giftItems[]` 缺少 `couponNo/couponNos/couponInstances`。
- `~/.local/bin/mvn -q -pl hellokitty-park-promotion-service -am -Dtest=PromotionMarketingRuntimeControllerTest,MybatisPromotionDataRepositoryTest,PromotionServiceTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过。
- `~/.local/bin/mvn -q -pl hellokitty-park-bff-service -am -Dtest=BffFreeClaimActivityControllerTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过。
- `~/.local/bin/mvn -q -pl hellokitty-park-promotion-service,hellokitty-park-bff-service -am -DskipTests -Dcode.quality.skip=true compile` 通过。

## 待发布模块

- `promotion`
- `bff`

本次只提交并推送 `uat`、合并推送 `prod`，不执行 Jenkins 发布。
