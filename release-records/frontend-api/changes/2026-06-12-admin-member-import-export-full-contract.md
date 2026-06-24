# admin-config 会员导入和导出全量契约补齐

- 日期：2026-06-12
- 影响端：后端管理平台
- 后端模块：`hellokitty-park-admin-config-service`
- 前端仓库处理：只读，依据 `hkp-admin/docs/codex/admin-api-requirements/member-center.md@54a227c`

## 变更摘要

补齐会员中心文档要求的导入和导出契约：

- `POST /api/admin-config/members/imports/upload` 新增 `multipart/form-data` 入口，接收 `importType=profile/tag/legacyBind`、`file`、`operator?`。
- multipart 导入当前登记 uploaded 任务，写入 `fileName/contentType/fileSize/importType` 到任务快照；JSON 上传也支持 `importType?` 并默认 `profile`；响应返回 `importType/taskStatus/failedReason/errorRows` 等前端字段；不保存文件内容，不同步写会员资料。
- `POST /api/admin-config/members/exports` 支持 `exportObject=profile/address/code/change/blacklist/asset`，创建 queued 任务。
- `GET /api/admin-config/members/exports` 支持按 `exportObject` 查询；`profile` 兼容历史 `profiles`。
- `GET /api/admin-config/members/exports/{exportId}/download` 行为不变：文件未生成时返回 `ADMIN_MEMBER_EXPORT_TASK_FILE_NOT_READY`，不返回假下载地址。

## 前端影响

- 管理后台按文档提交 multipart 导入时不再因为 JSON-only 映射返回 415。
- 导出记录页可为档案、地址、会员码、变更记录、黑名单和资产统一创建任务；这些任务目前仅登记 queued 状态，等待后续异步 worker 生成文件。
- 不需要前端伪造下载链接；下载仍以下载接口实时结果为准。

## 数据库与权限

- 新增幂等迁移 `V35__extend_admin_member_export_import_contract.sql`：
  - 扩展 `admin_member_export_task.export_type` check，允许 `profile/profiles/address/code/change/blacklist/asset`。
  - 新增 `idx_admin_member_export_task_type_status`。
- 未新增导入文件存储字段；multipart 文件元数据保存在 `admin_member_import_task.submit_payload`。
- 权限复用既有 `API_ADMIN_MEMBER_READ`、`API_ADMIN_MEMBER_CREATE`、`API_ADMIN_MEMBER_IMPORT_UPLOAD`、`API_ADMIN_MEMBER_EXPORT_CREATE` 等通配/专用权限，`SUPER_ADMIN` 已覆盖。

## 本地验证

- `xmllint --noout hellokitty-park-admin-config-service/src/main/resources/mapper/MemberAdminMapper.xml`：通过。
- Java SQL leak scan 覆盖本次触达的 Controller/Service/Repository/Mapper interface：无业务 SQL 命中。
- `git diff --check`：通过。
- `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile`：通过。
- `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am test-compile`：通过。

## 发布状态

- 已提交 `51e4fac`，并以 `c521a43` 适配 `MemberAdminRepositoryTest` 的导出任务 mapper 新签名，均已推送 `uat`。
- UAT 已执行 `V35__extend_admin_member_export_import_contract.sql`；`ck_admin_member_export_type` 已允许 `profile/profiles/address/code/change/blacklist/asset`，`idx_admin_member_export_task_type_status` 已存在。
- UAT 通过 Jenkins job shell fallback 发布 `admin-config`，服务健康检查返回 `UP`。
- UAT 验证：后台登录态 `GET /api/admin-config/members/exports?exportObject=address&page=1&pageSize=1` 返回 200，响应保持 `{ total, list }` 分页结构。
