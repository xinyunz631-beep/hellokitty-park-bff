# 管理后台工作台接口切换 admin-config 标准前缀

## 背景

UAT 管理后台首页实时总览仍请求旧公共路径 `GET /api/dashboard/overview`，线上同源网关会进入非管理端鉴权链路，导致已登录后台账号仍返回 `401 Unauthorized`。

## 变更

本次在 `AdminLegacyPlatformController` 保留旧路径，同时新增管理端标准前缀：

| 能力 | 新标准路径 | 兼容旧路径 |
| --- | --- | --- |
| 业务域摘要 | `GET /api/admin-config/domains/summary` | `GET /api/domains/summary` |
| 发布状态 | `GET /api/admin-config/domains/publish-statuses` | `GET /api/domains/publish-statuses` |
| 工作台概览 | `GET /api/admin-config/dashboard/overview` | `GET /api/dashboard/overview` |
| 模块记录列表 | `GET /api/admin-config/modules/{moduleKey}/records` | `GET /api/modules/{moduleKey}/records` |
| 新增模块记录 | `POST /api/admin-config/modules/{moduleKey}/records` | `POST /api/modules/{moduleKey}/records` |

## 前端影响

- `hkp-admin` 应把工作台、业务域摘要和模块记录请求统一切到 `/admin-config/**` service 路径。
- 由于 `hkp-admin/src/services/request.ts` 的 `baseURL=/api`，前端 service 中的 `/admin-config/dashboard/overview` 会请求到公网 `/api/admin-config/dashboard/overview`。
- `/api/admin-config/**` 继续使用后台控制台登录态：`Authorization: Bearer <accessToken>`。
- 旧 `/api/dashboard/**`、`/api/domains/**`、`/api/modules/**` 仅作为兼容路径保留，不建议新前端继续使用。

## 验证

- 本地后端：`mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile` 通过。
- 本地前端：`corepack yarn check:routes`、`corepack yarn typecheck`、`NODE_OPTIONS=--openssl-legacy-provider corepack yarn build` 通过。
- UAT 后端：已提交并推送 `3c869f4` 到 `uat`，通过服务器侧 Jenkins job shell fallback 发布 `admin-config`，`127.0.0.1:8086/actuator/health` 返回 `UP`。
- UAT 前端：已提交并推送 hkp-admin `2dd1af8` 到 `feature/admin-business-platform`，GitHub Actions `27874679294` 发布成功，当前 release 为 `/opt/hellokitty-park/static/hkp-admin/releases/16-2dd1af8deeb6`。
- UAT 接口：后台登录态请求 `GET /api/admin-config/dashboard/overview` 返回 HTTP `200`、`success=true`、`code=OK`，响应包含 `metrics/trafficTrend/channelOrders/businessRevenue/attractionRanks/moduleHealth/todos/updatedAt`。
- UAT 前端产物：`/admin/` 返回 HTTP `200`，`p__dashboard__index.64f3cbd0.async.js` 包含 `admin-config/dashboard/overview`，旧 `/dashboard/overview` 字符串仅保留在全局 mock bundle 中。
