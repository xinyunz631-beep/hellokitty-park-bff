# 管理端发券批次创建改为显式业务决策

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`d901b70 fix(admin-config): 收紧发券批次创建默认业务决策`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin
- 变更类型：请求边界收紧 / 必填校验补齐 / 无新增路径

## 变更摘要

`hkp-admin@f4535fa` 已把两处“创建发券批次”入口的默认业务决策全部撤掉：页面不再默认发券方式、库存模式、单次发放张数、有效期口径、生效方式、投放渠道或发放时间。后端 `POST /api/admin-config/marketing/coupon-batches` 现在同步收紧，不再静默补这些默认值。

创建请求必须由运营显式提交批次业务配置；系统身份、库存水位、运行态和模板标题继续由后端生成或按模板事实回填。缺字段时，后端直接返回稳定业务校验错误，而不是继续落一条带默认值的批次草稿。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/coupon-batches` | 后端会静默补 `batchType=claim`、`channels=['miniProgram']`、`budgetAmount=0`、`startAt=now` 等默认值，`templateTitle` 也可能落成固定文案 | 后端只接受运营显式确认的批次业务配置；缺少业务决策字段直接返回稳定业务校验错误；`templateTitle` 按 `templateId` 回填真实券模板标题 | `hkp-admin@f4535fa` 已移除批次创建默认值；创建请求按表单显式输入提交 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：
  - `templateId`
  - `batchName`
  - `batchType`
  - `stockLimitMode`
  - `sendNumber`
  - `budgetAmount`
  - `validityType`
  - `effectType`
  - `startAt`
  - `channels[]`
- 条件必填：
  - `stockLimitMode=finite` 时必须提交 `totalStock`
  - `validityType=afterIssue` 时必须提交 `validDaysAfterIssue`
  - `effectType=fixedHour` 时必须提交 `effectDelayHours`
  - `effectType=afterDays` 时必须提交 `effectDelayDays`
- Header/鉴权变化：无
- 业务码：
  - 缺少上述字段时返回 `400 ADMIN_MARKETING_COUPON_BATCH_FIELD_REQUIRED`
  - 枚举值非法、库存/张数非正数、预算小于 0 等非法值返回 `400 ADMIN_MARKETING_COUPON_BATCH_FIELD_INVALID`

## 响应变化

- 新增字段：无
- 删除字段：无
- 数据行为：
  - `templateTitle` 不再信任前端传值，统一按 `templateId` 读取真实券模板标题后回填
  - `stockLimitMode=unlimited` 时，后端会把 `totalStock` 归一成 `0`
  - `approvalStatus/batchStatus/riskLevel` 等运行态字段继续由后端默认状态机生成

## 前端改造

- 是否需要改造：否
- 改造点：
  - `hkp-admin@f4535fa` 已撤掉发券批次创建的默认业务决策
- 兼容策略：
  - 旧前端或手工请求继续省略业务决策字段时，不再生成带默认值的批次草稿，而是直接收到稳定业务错误

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest#createCouponBatchRejectsMissingBatchType,MarketingAdminRepositoryTest#createCouponBatchRejectsMissingChannels,MarketingAdminRepositoryTest#createCouponBatchRequiresExplicitBusinessDecisionsAndDerivesTemplateIdentity -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- UAT 外部探针：
  - 匿名 `GET /api/admin-config/marketing/coupon-batches?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/coupon-batches` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`

## 备注

- 这轮只收紧发券批次创建边界，不新增券批次列表/详情路径，也不改变既有批次状态流、库存调整、领券活动或发券任务链路。
- `nextActions[]` 仍是后续对象链继续收口的独立事项，这轮没有顺带扩改。
