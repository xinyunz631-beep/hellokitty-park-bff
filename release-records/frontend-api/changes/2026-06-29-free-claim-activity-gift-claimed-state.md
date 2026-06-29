# 免费领券活动子券已领状态补齐

## 背景

`hkp-admin@1ae661c` 补充免费领券小程序契约：活动 `giftItems[]` 必须稳定返回 `giftId`、展示名和当前会员在子项维度的领取状态。历史活动里会员已领过的子券不能继续显示为“领取”。

## 后端变更

| 范围 | 变更 |
| --- | --- |
| promotion runtime | `/api/promotion/runtime/mini-program/marketing/claim-activities` 和详情在返回 `giftItems[]` 时，按 `activityId + 当前登录会员 + couponTemplateId/templateNo` 查询 CRM 券实例数量 |
| promotion runtime | 已领子券返回 `claimedByCurrentMember>0`、`canClaim=false`、`cannotClaimReason=当前会员已领取`；未领且活动可领、库存可用的子券继续返回 `canClaim=true` |
| 小程序 BFF | `/api/bff/activity-center/free-claim-activities` 和详情继续从登录态注入当前用户，透传并兜底 gift 级 `giftId/displayName/claimedByCurrentMember/canClaim/cannotClaimReason` |

## 前端影响

- 小程序活动卡和详情页可以直接按 `giftItems[].claimedByCurrentMember > 0` 或 `giftItems[].canClaim=false` 把按钮展示为“已领取”。
- 单券直领继续使用 `giftItems[].giftId`；不要用 `giftObjectId` 代替 gift 身份。
- 前端仍不能传 `memberNo/openId/externalUserId/phone/userId` 影响领取状态，当前会员身份只来自 BFF 登录态。

## 验证

- 新增 `PromotionMarketingRuntimeControllerTest#claimActivityShouldDecorateGiftItemsWithCurrentMemberClaimedState`，先验证修复前缺少 `giftItems[].claimedByCurrentMember` 失败，再修复通过。
- `~/.local/bin/mvn -pl hellokitty-park-promotion-service -am -Dtest=PromotionMarketingRuntimeControllerTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过。

## 待发布模块

- `promotion`
- `bff`

本次只提交并推送 `uat`、合并推送 `prod`，不执行 Jenkins 发布。
