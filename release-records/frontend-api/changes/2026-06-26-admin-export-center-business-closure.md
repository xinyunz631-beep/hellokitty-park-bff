# 管理端导出下载中心业务页创建闭环

- 日期：2026-06-26
- 影响端：后端管理平台、hkp-admin
- 类型：新增接口/导出文件生成/数据库迁移/契约闭环
- 来源契约：`hkp-admin@feature/admin-business-platform:docs/codex/admin-api-requirements/export-download-center.md`、`docs/codex/admin-api-requirements/latest.md`
- 后端模块：`hellokitty-park-admin-config-service`

## 背景

前端契约要求下载中心只负责任务列表、详情和下载，业务页面负责创建导出任务。后端原实现只有 `GET /export-center/tasks`、`download`、`retry`，缺少统一创建、详情、预估和字段选项；订单财务导出也只写 queued 任务，未生成真实文件。

## 本次补齐

- 新增 `GET /api/admin-config/export-center/tasks/{taskId}` 查询任务详情。
- 新增 `POST /api/admin-config/export-center/tasks` 统一创建入口：
  - 会员、营销券、发券失败行、三方券继续复用既有真实业务导出入口。
  - 票务、商城、酒店、审计日志写入新通用任务表 `admin_export_center_task`；后续按最新导出契约调整为后台生成 CSV/XLSX 文件。
  - 订单明细和订单财务均走 `/orders/reconciliation/export` 专项任务表，不进入下载中心列表。
- 新增 `POST /api/admin-config/export-center/estimate`，返回 `estimatedCount/largeTask/warnings/sensitiveColumns/allowedColumns`。
- 新增 `GET /api/admin-config/export-center/options`，返回业务域、导出对象、字段定义、模板和格式。
- 新增 `GET /api/admin-config/export-center/tasks/{taskId}/file`，用于通用导出任务文件流下载。
- 订单财务 `POST /api/admin-config/orders/reconciliation/export` 闭环生成文件；后续按最新导出契约调整为创建时返回 `queued`，后台完成后返回 `finished/downloadUrl/filePath`，失败记录 `failed/failureReason`。
- 新增 `GET /api/admin-config/orders/reconciliation/export-tasks/{taskId}/file` 下载订单财务导出文件。

2026-06-26 后续修正：最新契约 `export-download-backend-required-2026-06-26.md@707fb1fd1f` 已将订单明细也收口到订单中心专项导出。全局导出中心创建或预估 `orderDetail/orderFinance` 时返回 `ADMIN_EXPORT_ORDER_DOMAIN_UNSUPPORTED`；订单明细导出使用 `/api/admin-config/orders/reconciliation/export` 且 `exportType=orders`。

2026-06-26 后续修正：最新契约要求导出创建接口快速返回 `queued` 并由后台任务生成文件；异步化口径以 `2026-06-26-admin-export-task-async-worker.md` 为准。

## 前端影响

- 下载中心页面继续只读 `GET /api/admin-config/export-center/tasks`、详情、下载和重试，不应该显示创建全部导出的入口。
- 各业务页可调用 `POST /api/admin-config/export-center/tasks` 创建对应导出任务；三方券失败/码清单和发券失败行需要在请求体或 `filters` 内传业务 ID。
- 订单查询当前筛选导出和订单财务页都走专项 `/orders/reconciliation/export`，分别传 `exportType=orders/reconciliation`；不传 `exportType` 时兼容财务对账。
- 文件有效期为 7 天，过期任务在下载中心派生为 `expired`。

## 数据库

- 新增迁移：`V61__complete_admin_export_center_business_closure.sql`
- 新增表：`admin_export_center_task`
- 新增/更新权限：`API_ADMIN_EXPORT_CENTER_READ/DETAIL/DOWNLOAD/CREATE/ESTIMATE/RETRY`

## 发布和验证

- 待发布模块：`admin-config`
- 本地验证：
  - `mvn -pl hellokitty-park-admin-config-service -am -DskipTests compile`
- 本轮只提交代码和接口记录，不触发 Jenkins 发布；发布后需验证：
  - 匿名访问新增导出中心接口返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
  - 登录态 `GET /api/admin-config/export-center/options` 返回 domains/objects/columns/formats。
  - 登录态 `POST /api/admin-config/export-center/estimate` 返回预计数量和字段提示。
  - 创建 `ticketProduct/mallProduct/hotelProfile/operationAudit` 等通用导出任务后，列表可见且 `downloadUrl` 可下载文件。
  - 创建 `exportType=orders/reconciliation` 订单中心导出后，`/orders/reconciliation/export-tasks/{taskId}/download` 返回文件 URL，文件端点返回 CSV/XLSX。
