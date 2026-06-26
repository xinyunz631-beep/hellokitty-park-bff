# 管理端会员中心 P0 后端闭环补齐

## 基本信息

- 日期：2026-06-22
- 环境：UAT
- 影响端：后端管理平台、hkp-admin
- 变更类型：行为补齐 / 文件导出 / 批量任务同步执行 / 去 mock 兜底

## 变更摘要

本次补齐会员中心 P0 后端缺口，重点把已经存在但未闭环的任务类接口改为可落地的任务闭环行为。会员导出接口已在 2026-06-26 按最新导出契约调整为创建时返回 `queued`，后台生成文件。

后端保持现有 `/api/admin-config/members/**` 路径和管理端 Bearer 鉴权要求不变；前端无需切回 mock。

## 行为变化

- 会员导出：`profiles/export` 和通用 `exports` 创建后写入 `queued` 任务，后台生成 CSV/XLSX 文件；任务完成后返回 `finished`、`downloadUrl`、`filePath`。
- 导出文件：新增 `GET /api/admin-config/members/profiles/export-tasks/{taskId}/file` 和 `GET /api/admin-config/members/exports/{exportId}/file` 返回文件流。
- 批量导入：multipart 上传会解析 CSV/XLSX；submit 会同步执行 `profile/tag/legacyBind`，并回填 `totalCount/successCount/failCount/errorRows`。
- 资产批调：上传解析明细，submit 同步调整会员本金、赠送金、积分和成长值，并记录变更日志。
- 权益发放：multipart 名单会同步追加 `claimRecords/grantBatches`；批次返回 `finished/partialFinished/failed`。
- 黑名单：`status=removed` 不再返回空页，改为从 `removeBlacklist` 操作日志派生移出历史。
- 会员详情：`rightsCards` 从权益领取记录派生；无记录才返回空数组。
- 变更记录：新日志写入 `beforeValue/afterValue` JSON 快照，历史日志兼容旧 payload。

## 涉及接口

- `POST /api/admin-config/members/profiles/export`
- `GET /api/admin-config/members/profiles/export-tasks/{taskId}/download`
- `GET /api/admin-config/members/profiles/export-tasks/{taskId}/file`
- `POST /api/admin-config/members/exports`
- `GET /api/admin-config/members/exports/{exportId}/download`
- `GET /api/admin-config/members/exports/{exportId}/file`
- `POST /api/admin-config/members/imports/upload`
- `POST /api/admin-config/members/imports/{taskId}/submit`
- `POST /api/admin-config/members/asset-adjustments/upload`
- `POST /api/admin-config/members/asset-adjustments/{taskId}/submit`
- `GET /api/admin-config/members/blacklist?status=removed`
- `POST /api/admin-config/members/benefits/{id}/grant`
- `GET /api/admin-config/members/change-records`
- `GET /api/admin-config/members/profiles/{memberNo}`

## 前端注意

- 导出下载优先使用 `downloadUrl` 指向的 `/file` 端点；`/download` 仍只返回 `{ downloadUrl }`。
- 导入/批调提交后不需要轮询 worker 执行，直接读返回体里的 `status/taskStatus` 和错误行。
- multipart 文件支持 CSV、XLS、XLSX；首行作为字段名。常用字段支持英文和中文表头，如 `memberNo/会员编号`、`phone/手机号`、`cardNo/会员卡号`、`principalChangeCent/本金调整分`。
- JSON 上传仍可直接传 `rows`，用于联调和小批量录入。

## 验证记录

- `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- Java 侧 SQL 泄漏扫描无命中，新增业务 SQL 均在 `MemberAdminMapper.xml`。
- 已提交 `b806714` 并推送 `uat`。
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config`；构建模块 `hellokitty-park-admin-config-service` 成功，服务 `hellokitty-admin-config` 重启后 RUNNING。
- 外网 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/status` 返回 `200 success=true status=UP`，traceId=`182b1c5ea9244b77af1c030ea2a79fdf`。
- 匿名 `GET /api/admin-config/members/exports?current=1&pageSize=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，traceId=`fd471b64913347e8a44142536fa5f3aa`，验证管理端鉴权链路正常。
- 匿名 `GET /api/admin-config/members/profiles/export-tasks/NOT_EXISTS/file` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，traceId=`b8e0b697cfe04134a0e9bc54ef08a4d3`。
- 登录态业务写入级验证待测试或前端使用有效控制台 token 执行：导出文件下载、CSV/XLSX 导入、资产批调、权益发放、黑名单移出历史。
