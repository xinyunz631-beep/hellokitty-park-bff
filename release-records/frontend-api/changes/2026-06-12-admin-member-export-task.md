# admin-config 会员档案导出任务

- 日期：2026-06-12
- 影响端：后端管理平台
- 后端模块：`hellokitty-park-admin-config-service`
- 前端仓库处理：只读，未修改 `hkp-admin`

## 变更摘要

本次接续 admin-config 迁移版本 `V33__create_admin_member_export_task.sql`，为会员中心补齐会员档案导出任务的后端存储和下载占位行为：

- `POST /api/admin-config/members/profiles/export` 创建 `admin_member_export_task` queued 任务。
- `GET /api/admin-config/members/profiles/export-tasks` 分页查询会员档案导出任务，支持 `keyword/status/startAt/endAt`。
- `GET /api/admin-config/members/profiles/export-tasks/{taskId}/download` 仅在任务已有 `downloadUrl` 时返回下载地址；文件未生成时返回 `ADMIN_MEMBER_EXPORT_TASK_FILE_NOT_READY`。
- 新增 `API_ADMIN_MEMBER_EXPORT_CREATE`、`API_ADMIN_MEMBER_EXPORT_TASK_READ`、`API_ADMIN_MEMBER_EXPORT_TASK_DOWNLOAD` 权限并授权 `SUPER_ADMIN`。

## 前端影响

- 前端可按订单对账导出任务相同模式接会员档案导出：创建成功后展示 `queued`，不要期待同步下载文件。
- 下载按钮应处理 `ADMIN_MEMBER_EXPORT_TASK_FILE_NOT_READY`，提示文件尚未生成。
- 创建请求 `exportFormat` 必填，支持 `xlsx/csv`；`filters` 可带 `keyword/status/startAt/endAt`，`columns` 可传字符串或对象数组。
- 管理端鉴权仍由 admin gateway/console 权限层处理，继续使用 `Authorization: Bearer <accessToken>`。

## 未做范围

- 未实现导出文件真实生成、上传和 `downloadUrl` 回填 worker。
- 未新增会员导入接口；当前前端 `src/services/member.ts` 没有导入调用。

## 本地验证

- `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile`：通过。
- `~/.local/bin/mvn -q -Dcode.quality.skip=true -Dsurefire.failIfNoSpecifiedTests=false -pl hellokitty-park-admin-config-service -am -Dtest=MemberAdminRepositoryTest test`：通过。

## 发布状态

- 本地代码和 API 记录已补，尚未发布 UAT。
- 发布前需要确认 `V33__create_admin_member_export_task.sql` 随 admin-config Flyway 执行。
