# 管理端营销创建链路改为显式投放策略

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`f0261e2 fix(admin-config): 收紧券包活动发券创建默认策略`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin
- 变更类型：请求边界收紧 / 必填校验补齐 / 无新增路径

## 变更摘要

`hkp-admin@87365e5` 和 `hkp-admin@1a2d68d` 已把券包模板、券包批次、领券活动、定向发券任务四条创建链路的默认业务决策全部撤掉：页面只继承来源对象身份和上下文，不再默认库存、限领、渠道、活动范围、通知、去重或黑名单策略。

后端 `admin-config` 现在同步收紧这四条创建接口，不再把缺失业务配置静默补成草稿记录。缺字段直接返回稳定业务校验错误，运行态字段和对象主键继续由后端生成。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/coupon-packages` | 后端会静默补 `packageType/packageStockMode/claimLimitPerMember/channels/effectiveAt` 等默认值 | 只接受运营显式填写的券包模板、人群和包内券规则；缺字段直接返回稳定业务校验错误 | `hkp-admin@87365e5` 已撤掉券包模板创建默认值 |
| POST | `/api/admin-config/marketing/coupon-packages/{packageId}/batches` | 后端会静默补库存、预算、时效、渠道和结算主体 | 只接受运营显式填写的券包批次配置；缺字段直接返回稳定业务校验错误 | `hkp-admin@87365e5` 已撤掉券包批次创建默认值 |
| POST | `/api/admin-config/marketing/claim-activities` | 后端会用默认展示位、默认分组、默认限领和默认参与策略补齐活动草稿 | 只接受运营显式填写的活动范围和礼品策略；缺字段直接返回稳定业务校验错误 | `hkp-admin@1a2d68d` 已撤掉领券活动创建默认值 |
| POST | `/api/admin-config/marketing/issue-tasks` | 后端会静默补默认发券对象、发券渠道、张数、有效期和风控策略 | 只接受运营显式填写的发券任务策略；缺字段直接返回稳定业务校验错误 | `hkp-admin@1a2d68d` 已撤掉发券任务创建默认值 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：
  - `POST /coupon-packages`：
    - `packageName`
    - `packageType`
    - `packageStockMode`
    - `claimLimitPerMember`
    - `channels[]`
    - `effectiveAt`
    - `expiredAt`
    - `packageItems[]`
  - `POST /coupon-packages/{packageId}/batches`：
    - `batchName`
    - `stockLimitMode`
    - `sendNumber`
    - `budgetAmount`
    - `validityType`
    - `effectType`
    - `startAt`
    - `endAt`
    - `channels[]`
    - `settlementSubject`
  - `POST /claim-activities`：
    - `activityName`
    - `activityType`
    - `batchId`
    - `placement`
    - `displayTab`
    - `claimMethod`
    - `pagePath`
    - `eligibilityType`
    - `participateLimitType`
    - `giftJoinType`
    - `giftSendType`
    - `claimLimitPerMember`
    - `sortOrder`
    - `startAt`
    - `endAt`
    - `giftItems[]`
  - `POST /issue-tasks`：
    - `taskName`
    - `batchId`
    - `issueMode`
    - `issueTargetType`
    - `relateChannel`
    - `sendNumber`
    - `validityType`
    - `effectType`
    - `duplicateStrategy`
    - `blacklistPolicy`
- 条件必填：
  - `POST /coupon-packages`：
    - `packageStockMode=finite` 时必须提交 `totalStock`
    - `packageItems[].validityType=afterIssue` 时必须提交 `validDaysAfterIssue`
    - `packageItems[].validityType=fixed` 时必须提交 `effectStartAt/effectEndAt`
    - `packageItems[].effectType=fixedHour/afterDays` 时必须提交对应延迟字段
  - `POST /coupon-packages/{packageId}/batches`：
    - `stockLimitMode=finite` 时必须提交 `totalStock`
    - `validityType=afterIssue` 时必须提交 `validDaysAfterIssue`
    - `effectType=fixedHour/afterDays` 时必须提交对应延迟字段
  - `POST /claim-activities`：
    - `eligibilityType!=all` 时必须提交 `eligibilityRules[]`
    - `participateLimitType=total/period` 时必须提交对应次数字段
    - `giftItems[]` 必须显式提交 `giftType/giftObjectId/giftTotalCount/sendNumber`
  - `POST /issue-tasks`：
    - `issueTargetType=singleMember` 时必须提交 `targetMobile`
    - `issueTargetType=segment` 时必须提交 `segmentId`
    - `validityType=afterIssue/fixed` 和 `effectType=fixedHour/afterDays` 时必须提交对应时效字段
    - `notifyEnabled=true` 时必须提交 `notifyChannels[]`
- Header/鉴权变化：无
- 业务码：
  - `POST /coupon-packages`：`ADMIN_MARKETING_COUPON_PACKAGE_FIELD_REQUIRED`、`ADMIN_MARKETING_COUPON_PACKAGE_FIELD_INVALID`
  - `POST /coupon-packages/{packageId}/batches`：`ADMIN_MARKETING_COUPON_PACKAGE_BATCH_FIELD_REQUIRED`、`ADMIN_MARKETING_COUPON_PACKAGE_BATCH_FIELD_INVALID`
  - `POST /claim-activities`：`ADMIN_MARKETING_CLAIM_ACTIVITY_FIELD_REQUIRED`、`ADMIN_MARKETING_CLAIM_ACTIVITY_FIELD_INVALID`
  - `POST /issue-tasks`：`ADMIN_MARKETING_ISSUE_TASK_FIELD_REQUIRED`、`ADMIN_MARKETING_ISSUE_TASK_FIELD_INVALID`

## 响应变化

- 新增字段：无
- 删除字段：无
- 数据行为：
  - 运行态字段、审计流水、状态流和对象主键继续由后端生成
  - `POST /coupon-packages` 仍会忽略 `publishStatus/packageStatus/lockStatus/availableStock/...` 这类服务端事实字段
  - `POST /coupon-packages/{packageId}/batches` 仍按路径里的 `packageId` 和模板事实回填 `templateId/templateTitle`
  - `POST /claim-activities` 仍保持 `giftItems[].giftType=couponPackage` 阻断
  - `POST /issue-tasks` 仍兼容普通优惠券 `issueItems[]`，但不再替任务策略补默认值

## 前端改造

- 是否需要改造：否
- 改造点：
  - `hkp-admin@87365e5` 已撤掉券包模板和券包批次创建默认值
  - `hkp-admin@1a2d68d` 已撤掉领券活动和发券任务创建默认值
- 兼容策略：
  - 旧前端或手工请求继续省略关键策略字段时，不再生成带默认值的草稿记录，而是直接收到稳定业务错误

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- UAT 外部探针：
  - 匿名 `GET /api/admin-config/marketing/coupon-packages?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/coupon-packages/package-smoke/batches` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/claim-activities` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/issue-tasks` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`

## 备注

- 这轮只收紧创建入口默认策略，不新增路径，也不改既有状态流、列表查询或执行链路。
- 控制台登录态实测还需要补一轮，重点看缺字段时是否稳定返回这四组业务码。
