# 管理端会员中心 P0 后端闭环补齐

## 基本信息

- 日期：2026-06-22
- 环境：待发布 UAT
- 影响端：后端管理平台、hkp-admin
- 变更类型：行为补齐 / 文件导出 / 批量任务同步执行 / 去 mock 兜底

## 变更摘要

本次补齐会员中心 P0 后端缺口，重点把已经存在但未闭环的任务类接口从“只登记任务/等待后续 worker”改为可直接落地的同步行为。

后端保持现有 `/api/admin-config/members/**` 路径和管理端 Bearer 鉴权要求不变；前端无需切回 mock。

## 行为变化

- 会员导出：`profiles/export` 和通用 `exports` 创建后同步生成 CSV/XLSX 文件，任务成功返回 `finished`、`downloadUrl`、`filePath`。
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

## 本地验证

- `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- Java 侧 SQL 泄漏扫描无命中，新增业务 SQL 均在 `MemberAdminMapper.xml`。

## 待 UAT 验证

- 管理端登录态创建 profile/address/code/change/blacklist/asset 导出，确认返回 `finished` 且 `/file` 可下载。
- 上传 1-2 行 CSV 会员导入，确认 submit 后会员详情可查、错误行可分页读取。
- 上传资产批调 CSV，确认会员余额/积分变化和变更记录前后快照。
- 上传权益发放名单，确认会员详情 `rightsCards/benefitRecords` 出现领取记录。
- 黑名单加入再移出后，确认 `status=removed` 返回移出历史。
