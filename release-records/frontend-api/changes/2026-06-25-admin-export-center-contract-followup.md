# 管理端导出下载中心契约跟进

- 日期：2026-06-25
- 影响端：后端管理平台、hkp-admin
- 类型：契约对齐/字段口径修复/数据库迁移
- 来源契约：`hkp-admin@feature/admin-business-platform:docs/codex/admin-api-requirements/export-download-center.md`
- 后端模块：`hellokitty-park-admin-config-service`

## 背景

前端最新入口已调整为系统设置下的 `/system/settings/exports`，统一下载中心后续会切到 `/api/admin-config/export-center/tasks`。复核发现首版后端实现已提供列表、下载和重试，但仍有几个契约偏差：

- 列表只支持 `page/size`，未兼容前端通用分页 `current/pageSize`。
- `createdStartAt/createdEndAt` 不支持契约要求的 `YYYY-MM-DD HH:mm:ss`。
- `filtersSummary` 返回 JSON Map，不是稳定 string。
- 发券失败行导出只写操作流水，未进入统一任务列表。
- `bizDomain/exportObject` 返回 snake/大写口径，不利于前端按契约筛选。

## 本次补齐

- `GET /api/admin-config/export-center/tasks` 支持 `current/page` 和 `pageSize/size` 两组分页参数。
- 时间筛选支持 `YYYY-MM-DD`、`YYYY-MM-DD HH:mm:ss`、`YYYY-MM-DD HH:mm` 和 ISO offset 时间。
- 列表响应 `filtersSummary` 固定返回 string；无筛选时返回 `全部`。
- 发券失败行导出 `POST /api/admin-config/marketing/issue-tasks/{id}/failures/export` 生成文件后同步写入 `admin_marketing_coupon_export_task(export_type=issue_failure)`，可在统一下载中心查询和下载。
- 列表 `bizDomain` 返回 `member/coupon/thirdPartyCoupon`；查询传 `marketing` 时聚合营销券和三方券。
- 列表 `exportObject` 返回 `memberProfile/couponInstance/issueFailure/thirdPartyUploadFailure/thirdPartyCouponCode` 等 camelCase 值。
- `status=expired` 会匹配已完成但 `expiresAt` 早于当前时间的任务，并在列表中派生为 `expired`。

## 前端影响

- `/system/settings/exports` 后续切真实接口时，直接使用 `GET /api/admin-config/export-center/tasks`。
- 订单财务对账导出仍留在 `/trade/order/finance-risk?tab=exports`，不会进入全局下载中心。
- 发券失败行导出完成后可在下载中心出现，不需要前端回扫发券任务操作流水。
- 前端可按 `bizDomain/exportObject/status` 做筛选；状态含 `queued/processing/finished/failed/expired`。

## 数据库

- 新增迁移：`V59__extend_admin_export_center_issue_failure.sql`
- 作用：扩展 `admin_marketing_coupon_export_task.export_type` 约束，允许 `issue_failure`。

## 发布和验证

- 待发布模块：`admin-config`
- 本地验证：
  - `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
  - `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am test-compile`
- 本轮按契约规范只提交代码和接口记录，不触发 Jenkins 发布；发布后需验证：
  - 匿名 `GET /api/admin-config/export-center/tasks` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
  - 登录态 `GET /api/admin-config/export-center/tasks?current=1&pageSize=20&createdStartAt=2026-06-25%2000:00:00` 返回 200。
  - 创建发券失败行导出后，列表能查询到 `exportObject=issueFailure` 的任务。
  - `status=expired` 能过滤已完成且过期的任务，订单财务导出不出现在列表。
