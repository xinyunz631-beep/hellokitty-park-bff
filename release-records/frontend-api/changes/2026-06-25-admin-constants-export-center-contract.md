# 管理端全局常量和导出下载中心契约补齐

- 日期：2026-06-25
- 影响端：后端管理平台、hkp-admin
- 类型：新增接口/数据库迁移/去 mock 契约补齐
- 来源契约：`hkp-admin@feature/admin-business-platform:docs/codex/admin-api-requirements/basic-config-constants.md`、`docs/codex/admin-api-requirements/export-download-center.md`
- 后端模块：`hellokitty-park-admin-config-service`

## 涉及接口

- `GET /api/admin-config/constants/groups`
- `POST /api/admin-config/constants/groups`
- `PUT /api/admin-config/constants/groups/{groupId}`
- `DELETE /api/admin-config/constants/groups/{groupId}`
- `GET /api/admin-config/constants/items`
- `POST /api/admin-config/constants/items`
- `PUT /api/admin-config/constants/items/{itemId}`
- `DELETE /api/admin-config/constants/items/{itemId}`
- `GET /api/admin-config/constants/resolve`
- `POST /api/admin-config/constants/resolve-references`
- `GET /api/admin-config/constants/items/{itemId}/references`
- `GET /api/admin-config/export-center/tasks`
- `GET /api/admin-config/export-center/tasks/{taskId}/download`
- `POST /api/admin-config/export-center/tasks/{taskId}/retry`

## 前端影响

- `/system/settings/constants` 后续可以切真实全局常量接口，不再依赖系统设置 mock 快照。
- 常量项默认只返回启用项；历史业务快照需要展示禁用项时传 `includeDisabled=true` 或使用 `resolve-references`。
- 系统内置或已被业务引用的常量项不允许删除，且 `itemCode/value` 不允许修改；前端应展示后端稳定业务错误。
- `/system/settings/exports` 是当前下载中心入口；旧 `/data/exports` 只保留兼容跳转。后续可切 `export-center` service，统一读取会员、营销券、发券失败行和三方券导出任务；订单财务对账导出继续留在订单中心。
- 下载中心对 queued/processing/failed/expired 返回稳定业务错误码，不再把未生成文件伪装成可下载记录。

## 稳定错误码

- 常量中心：`ADMIN_CONSTANT_GROUP_CODE_DUPLICATED`、`ADMIN_CONSTANT_GROUP_NOT_FOUND`、`ADMIN_CONSTANT_GROUP_BUILT_IN_DELETE_FORBIDDEN`、`ADMIN_CONSTANT_GROUP_REFERENCED_DELETE_FORBIDDEN`、`ADMIN_CONSTANT_ITEM_CODE_DUPLICATED`、`ADMIN_CONSTANT_ITEM_NOT_FOUND`、`ADMIN_CONSTANT_ITEM_BUILT_IN_DELETE_FORBIDDEN`、`ADMIN_CONSTANT_ITEM_REFERENCED_DELETE_FORBIDDEN`、`ADMIN_CONSTANT_ITEM_VALUE_CHANGE_FORBIDDEN`、`ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED`
- 导出中心：`ADMIN_EXPORT_TASK_NOT_FOUND`、`ADMIN_EXPORT_TASK_FILE_NOT_READY`、`ADMIN_EXPORT_TASK_FAILED`、`ADMIN_EXPORT_TASK_EXPIRED`、`ADMIN_EXPORT_TASK_RETRY_STATUS_INVALID`、`ADMIN_EXPORT_TASK_QUERY_TIME_INVALID`

## 发布和验证

- 新增迁移：`V58__create_admin_constants_export_center.sql`
- 待发布模块：`admin-config`
- 本轮按契约规范只提交代码和接口记录，不触发 Jenkins 发布；发布后需验证：
  - 匿名访问 `/api/admin-config/constants/groups` 和 `/api/admin-config/export-center/tasks` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
  - 登录态查询常量分组返回 5 个票务种子分组。
  - 登录态查询导出中心不包含 `admin_order_export_task` 订单财务任务。
  - queued/processing 导出任务下载返回 `ADMIN_EXPORT_TASK_FILE_NOT_READY`。
