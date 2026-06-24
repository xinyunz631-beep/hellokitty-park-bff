# 管理端发券任务关闭 READY 假闭环

## 影响端

- 后端管理平台
- hkp-admin

## 类型

- 错误语义收紧
- 关闭假闭环
- 无新增路径

## 涉及接口

- `PATCH /api/admin-config/marketing/issue-tasks/{id}/operation`

## 背景

此前 `execute/retry` 命中大批量 `IMPORT/SEGMENT` 或无显式小批量收件人的任务时，后端会把任务置成 `taskStatus=ready`、`syncStatus=READY`，同时写 `crm_coupon_issue_shard=PENDING` 和 `TASK_READY` 流水。

但当前仓库并没有消费 `crm_coupon_issue_task / crm_coupon_issue_shard / crm_coupon_issue_recipient` 的异步 worker。继续返回 `READY` 只会制造“任务看起来会跑、实际上没人消费”的假闭环。

## 变更概览

| 接口 | 变更前 | 变更后 |
| --- | --- | --- |
| `PATCH /api/admin-config/marketing/issue-tasks/{id}/operation` | 大批量或需要 worker 的 `execute/retry` 返回 `taskStatus=ready`、`syncStatus=READY` | 直接返回 `400 ADMIN_MARKETING_ISSUE_TASK_ASYNC_WORKER_REQUIRED` |

## 前端影响

- 当前版本只允许 `SINGLE` 和小批量 `IMPORT/SEGMENT` 同步执行。
- 大批量发券任务在后台点击执行/重试时，前端需要展示稳定业务错误，不再把任务解释成“已进入 READY 等待执行”。
- 这次没有新增前端路径，也没有新增请求字段。

## 后端实现

- `MarketingAdminRepository.executeIssueTask(...)` 命中 `requiresWorker(...)` 时，直接抛 `BizException("ADMIN_MARKETING_ISSUE_TASK_ASYNC_WORKER_REQUIRED", "...")`。
- 不再写：
  - `taskStatus=ready`
  - `syncStatus=READY`
  - `workerRequired=true`
  - `crm_coupon_issue_shard=PENDING`
  - `TASK_READY` flow log

## 验证

- 定向测试：`mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- 本地编译：`mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
- `git diff --check`
- 运行时代码提交：`3cdc8b4 fix(admin-config): 关闭发券READY假闭环`
- 已推送 `origin/uat`
- 通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
- UAT 健康检查：`GET http://47.99.149.184:8086/actuator/health -> 200 UP`
- UAT 匿名探针：
  - `GET /api/admin-config/marketing/issue-tasks?page=1&size=1 -> 401 ADMIN_AUTH_TOKEN_MISSING`
  - `PATCH /api/admin-config/marketing/issue-tasks/task-smoke/operation -> 401 ADMIN_AUTH_TOKEN_MISSING`
