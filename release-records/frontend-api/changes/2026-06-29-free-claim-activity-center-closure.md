# 活动中心免费领券闭环接口补齐

## 背景

`hkp-admin@e5e3d64` 新增活动中心“免费领券”活动闭环契约，要求管理端使用 `/api/admin-config/activity-center/free-claim-activities/**`，小程序使用 `/api/bff/activity-center/free-claim-activities/**`，并且小程序先展示活动卡，再展示活动下的券。

旧接口 `/api/admin-config/marketing/claim-activities` 和 `/api/bff/promotion/coupons/claim` 只能覆盖一部分能力，缺少活动中心新前缀、小程序活动列表/详情/我的记录和领券幂等键。

## 后端变更

| 范围 | 变更 |
| --- | --- |
| 管理端 | 新增 `/api/admin-config/activity-center/free-claim-activities` 列表、详情、创建、编辑、操作、领取记录、效果统计、发布检查 |
| 小程序 BFF | 新增 `/api/bff/activity-center/free-claim-activities` 列表、详情、领取、我的记录 |
| promotion 运行态 | 新增活动列表、当前会员已领数量、当前会员活动领取记录内部接口 |
| 幂等 | `POST /api/bff/activity-center/free-claim-activities/{activityId}/claim` 要求 `idempotentKey`，后端持久化单券领取幂等，重复提交返回首次券结果，不重复发券 |
| 数据库 | promotion 服务新增 `V10__add_coupon_claim_idempotency.sql` 创建 `promotion_coupon_claim_operation` |

## 前端影响

- 管理端活动中心免费领券页可以切到 `/api/admin-config/activity-center/free-claim-activities/**`。
- 小程序领券中心应使用 `/api/bff/activity-center/free-claim-activities` 获取活动卡列表，不再把不同活动的券打平成一个列表。
- 小程序领取时必须传 `idempotentKey`；前端传 `memberNo/openId/externalUserId/phone/userId` 会被 BFF 忽略。
- 旧 `/api/admin-config/marketing/claim-activities` 和 `/api/bff/promotion/coupons/claim` 继续兼容。

## 验证

- `~/.local/bin/mvn -q -pl hellokitty-park-promotion-service -am -Dtest=PromotionServiceTest#claimCouponShouldReturnSameCouponForSameIdempotentKey -Dsurefire.failIfNoSpecifiedTests=false test`
- `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-promotion-service,hellokitty-park-bff-service -am -DskipTests compile`

## 待发布模块

- `admin-config`
- `promotion`
- `bff`

本次只提交并推送 `uat`、合并推送 `prod`，不执行 Jenkins 发布。
