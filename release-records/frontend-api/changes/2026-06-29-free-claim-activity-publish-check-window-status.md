# 免费领券发布检查状态和时间窗修复

日期：2026-06-29

前端契约来源：`hkp-admin@80e54854a768874514241af18d99e7331d6b6321:docs/codex/admin-api-requirements/free-claim-activity.md`

## 变更摘要

| 影响端 | 变更 |
| --- | --- |
| 后端管理平台 / hkp-admin | `POST /api/admin-config/activity-center/free-claim-activities/{activityId}/publish-check` 的发券批次状态白名单补齐 `running/pending`，避免种子批次 `batchStatus=running` 被误报“未启用或未上架” |
| 后端管理平台 / hkp-admin | 发布检查不再要求当前时间已经落入批次/券模板发放窗口；改为校验活动 `startAt/endAt` 与批次、模板 `issueStartAt/issueEndAt` 存在交集，支持提前配置明天或未来活动 |
| 后端管理平台 / hkp-admin | `PATCH /api/admin-config/activity-center/free-claim-activities/{activityId}/operation` 的 `publish/resume` 继续复用同一套发布检查，因此同步获得上述状态和时间窗修正 |

## 前端影响

- 前端无需改路径、请求字段或响应字段。
- 管理端继续提交免费领券活动的 `startAt/endAt`、`giftItems[].issueBatchId/batchId/giftObjectId`、`couponTemplateId/templateNo`。
- 若批次或模板发放窗口与活动时间完全不重叠，`publish-check.blockers[]` 仍会返回“发券批次 ... 不在可发放时间窗”或“优惠券模板 ... 不在可领取时间窗”。
- 若批次状态为 `running/pending` 且时间窗与活动有交集，发布检查不再误拦截，前端可继续展示通过结果并提交 `publish/resume`。

## 鉴权和签名

- 管理端接口由 admin gateway/console 权限层鉴权，调用时携带 `Authorization: Bearer <accessToken>`。
- 管理端接口不使用小程序 JWT，也不需要 `X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature`。

## 验证

- 红灯确认：旧实现对 `batchStatus=running` 返回 `发券批次 batch_family_center_001 未启用或未上架`；对未来活动和未来发放窗口返回批次、模板不在时间窗。
- 本地验证：`mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile` 通过。
- 本地定向方法级测试通过：
  - `FreeClaimActivityCenterControllerTest#publishCheckShouldResolveCouponBatchBeforeCouponTemplate`
  - `FreeClaimActivityCenterControllerTest#publishCheckShouldAcceptRunningCouponBatchStatus`
  - `FreeClaimActivityCenterControllerTest#publishCheckShouldAcceptFutureIssueWindowWhenItOverlapsActivityWindow`
- Maven surefire 定向测试仍被仓库既有过期测试阻断在 `testCompile`，阻断类包括 `CouponVerificationServiceTest`、`InternalMiniProgramTicketControllerTest`、`AdminConsoleSecurityPropertiesTest`；本次用单独 classpath 编译并通过临时 runner 执行目标测试方法。

## 发布

需要发布模块：`admin-config`。

不需要发布前端仓库；本记录仅供 hkp-admin 读取后端契约事实。
