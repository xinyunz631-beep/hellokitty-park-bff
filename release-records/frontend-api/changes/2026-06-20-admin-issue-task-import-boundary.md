# 管理端名单导入发券创建边界收紧

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`09056e1 fix(admin-config): 收紧名单导入发券创建边界`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin
- 变更类型：请求边界收紧 / 无新增路径

## 变更摘要

管理端新建发券任务时，后端不再接受名单导入模式遗留的 `importFileName`、`memberFileList` 这类前端伪传字段。创建任务只保留当前任务模式真正需要的配置，不再把历史导入文件名或导入成员快照写成任务事实。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/issue-tasks` | 后端会接收并存储 `importFileName/memberFileList` 这类名单导入遗留字段 | 后端忽略这两类字段，只保留当前任务配置本身 | `hkp-admin@836bbfd` 已经禁止在创建弹窗里走 `importFile` 入口 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无
- 请求边界：
  - 后端现在忽略 `importFileName`
  - 后端现在忽略 `memberFileList`

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：无新增
- 数据行为：
  - 新建任务返回不再包含前端伪传的 `importFileName/memberFileList`
  - 任务 `payload` 只保留当前模式真实需要的创建参数

## 前端改造

- 是否需要改造：否
- 改造点：
  - `hkp-admin@836bbfd` 已经把创建弹窗里的 `importFile` 入口下掉
  - `MarketingIssueTaskPayload` 已移除 `importFileName`
- 兼容策略：
  - 旧前端如果仍误传 `importFileName/memberFileList`，后端直接忽略，不报错、不落库

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- UAT 外部探针：
  - 匿名 `GET /api/admin-config/marketing/issue-tasks?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/issue-tasks` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
- 备注：
  - 这次只收紧创建输入边界，不改变 `PATCH /issue-tasks/{id}/operation` 的执行语义
