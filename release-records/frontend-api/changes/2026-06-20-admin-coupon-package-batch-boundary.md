# 管理端券包批次创建请求边界收紧

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`1014e07 fix(admin-config): 收紧券包批次请求边界`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin
- 变更类型：请求边界收紧 / 无新增路径

## 变更摘要

管理端已把券包批次创建请求从普通发券批次 DTO 中拆开。后端 `POST /api/admin-config/marketing/coupon-packages/{id}/batches` 现在同步收紧：请求体只承接券包批次字段，普通发券批次遗留字段和服务端事实字段不会再被原样写入批次记录。

券包批次身份继续只来自路径里的 `packageId`，模板标题和批次类型也继续由后端按券包模板事实回填，不再信任前端请求里的 `templateId/templateTitle/batchType` 之类旧字段。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/coupon-packages/{id}/batches` | 后端仍会接收并保存普通发券批次遗留字段与部分服务端事实字段 | 后端忽略 `templateId/templateTitle/couponTemplateId/batchType/externalBatchNo` 和 `availableStock/lockedStock/approvalStatus/batchStatus/riskLevel/linkedActivityIds/linkedTaskIds/auditRecords` 等旧字段，只按券包批次 DTO 和路径 `packageId` 生成批次 | `hkp-admin@332c050` 已将创建请求改为独立 `MarketingCouponPackageBatchPayload`，不再提交 `batchType: claim` |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无
- 请求边界：
  - 后端现在忽略 `templateId`
  - 后端现在忽略 `templateTitle`
  - 后端现在忽略 `couponTemplateId`
  - 后端现在忽略 `batchType`
  - 后端现在忽略 `externalBatchNo`
  - 后端现在忽略 `availableStock`
  - 后端现在忽略 `lockedStock`
  - 后端现在忽略 `approvalStatus`
  - 后端现在忽略 `batchStatus`
  - 后端现在忽略 `riskLevel`
  - 后端现在忽略 `linkedActivityIds`
  - 后端现在忽略 `linkedTaskIds`
  - 后端现在忽略 `auditRecords`

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：无新增
- 数据行为：
  - `templateId/templateTitle` 固定回填为当前券包模板
  - `batchType` 固定保持 `claim`
  - `availableStock/lockedStock/approvalStatus/batchStatus/riskLevel` 等事实字段继续以后端默认状态机口径返回

## 前端改造

- 是否需要改造：否
- 改造点：
  - `hkp-admin@332c050` 已拆分券包批次 DTO，并移除 `batchType: claim` 提交
- 兼容策略：
  - 旧前端即使继续误传普通发券批次字段或服务端事实字段，后端也会直接忽略，不报错、不落库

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

## 备注

- 这次只收紧券包批次创建请求边界，不新增券包批次专用列表/详情路径，也不改变现有券包模板状态流、券包赠送和券包实例路径。
