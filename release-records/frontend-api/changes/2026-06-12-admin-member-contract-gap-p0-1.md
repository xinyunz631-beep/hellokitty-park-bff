# admin-config 会员中心 P0-1 契约缺口补齐

- 日期：2026-06-12
- 影响端：后端管理平台
- 后端模块：`hellokitty-park-admin-config-service`
- 前端仓库处理：只读，未修改 `hkp-admin`

## 变更摘要

补齐前端会员中心文档要求但后端缺失的窄范围接口：

- `GET /api/admin-config/members/change-records` 读取会员档案操作日志，支持 `memberNo/keyword/changeType/startAt/endAt/current/pageSize`。
- `GET /api/admin-config/members/blacklist` 由会员档案 `blacklist_flag=true` 派生 active 黑名单列表；`status=removed` 当前返回空分页。
- `POST /api/admin-config/members/blacklist` 复用 profile operation `blacklist`，真实更新会员档案并写操作日志。
- `PATCH /api/admin-config/members/blacklist/{memberNo}/remove` 复用 profile operation `removeBlacklist`，真实更新会员档案并写操作日志。
- `POST /api/admin-config/members/exports`、`GET /api/admin-config/members/exports`、`GET /api/admin-config/members/exports/{exportId}/download` 作为通用导出路径，当前复用会员档案导出任务存储。

## 前端影响

- 这些路径不再 404；管理端继续使用控制台 `Authorization: Bearer <accessToken>`，权限由 admin gateway/console 权限层处理。
- 变更记录无历史操作日志时返回空分页；`beforeValue` 当前为空，`afterValue` 为操作 payload 快照。
- 黑名单写动作不会假成功：会员不存在返回 `ADMIN_MEMBER_PROFILE_NOT_FOUND`；列表只展示 active 黑名单，removed 历史当前无独立存储。
- 通用导出当前只支持 `exportObject=profile/profiles`，创建成功返回 queued 任务；其他 `exportObject` 返回 `ADMIN_MEMBER_EXPORT_OBJECT_UNSUPPORTED`。
- 下载文件未生成继续返回 `ADMIN_MEMBER_EXPORT_TASK_FILE_NOT_READY`。

## 数据库与权限

- 未新增表结构；复用 `crm_member_profile.blacklist_flag`、`admin_member_profile_operation_log`、`admin_member_export_task`。
- 本轮 P0-1 的 `change-records`、`blacklist`、通用 `/members/exports/**` 没有新增专属 Flyway 迁移。工作区已有 `V34__create_admin_member_import_scheme.sql` 属于会员导入/方案存储迁移，需要账政司/发布链路按已有改动一并确认；profile 导出任务表仍依赖待合入的 `V33__create_admin_member_export_task.sql`。
- 通用读写路径已被既有 `API_ADMIN_MEMBER_READ`、`API_ADMIN_MEMBER_CREATE`、`API_ADMIN_MEMBER_OPERATION` 通配权限覆盖。

## 本地验证

- 待执行 `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile`。

## 发布状态

- 本地代码和 API 记录已补，按用户要求不部署。
