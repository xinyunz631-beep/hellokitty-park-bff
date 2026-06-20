# 管理端三方券批次文件上传导入补齐

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`5eafaca feat(admin-config): 补齐三方券批次文件上传导入`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin
- 变更类型：新增接口 / 请求边界收紧 / 文件解析落库

## 变更摘要

管理端三方券批次现在补齐了旧链路要求的文件上传解析入口：

- 新增 `POST /api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/batches:upload`
- 接收 `.xlsx` 文件并由后端保存原文件、解析券码、落上传记录和三方券库存
- 导入结果由后端统一生成，不再信任前端伪传的批次身份、文件事实、状态和统计字段

同时，原有 JSON 直传券码行的 `POST /api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/batches` 也一起收紧了请求边界：`batchId/importBatchId/uploadRecordId/fileId/fileName/importFileName/fileUrl/fileHash/traceId/taskStatus/parseStatus/operator` 这类系统字段不会再被写入批次事实。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/batches` | 只支持请求体行数组导入，且仍会读取部分系统身份/文件字段 | 继续支持 JSON 行数组导入，但忽略系统身份、文件事实和运行态字段；批次/上传记录/状态/统计完全由后端生成 | 旧前端如果继续误传 `batchId/fileName/uploadRecordId` 等字段，不需要额外兜底，后端会直接忽略 |
| POST | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/batches:upload` | 不存在 | 新增 multipart 上传导入接口；后端保存 `.xlsx`、解析券码、写上传记录、失败行和失败文件 | `hkp-admin@4869119` 文档已要求补这条接口；后续前端上传控件直接走该路径 |

## 请求变化

- 新增路径：
  - `POST /api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/batches:upload`
- `:upload` 请求要求：
  - `Content-Type: multipart/form-data`
  - 必填 `file`
  - 必填 `batchName`
  - 可选 `providerBatchNo`
  - 可选 `duplicateStrategy`
  - 可选 `remark`
  - 可选 `idempotencyKey`
- `POST /batches` 请求边界收紧：
  - 后端忽略 `batchId`
  - 后端忽略 `importBatchId`
  - 后端忽略 `uploadRecordId`
  - 后端忽略 `fileId`
  - 后端忽略 `fileName/importFileName`
  - 后端忽略 `fileUrl/fileHash`
  - 后端忽略 `traceId/taskStatus/parseStatus`
  - 后端忽略 `operator`
  - 后端继续忽略 `defaultCodeStatus/uploadStatus/syncStatus/successCount/failCount/failureCount`
  - 后端继续忽略行级 `codeStatus/status`

## 响应变化

- `POST /batches:upload` 返回新增字段：
  - `importBatchNo`
  - `uploadRecordId`
  - `importTaskId`
  - `fileId`
  - `fileName`
  - `fileHash`
  - `fileUrl`
  - `taskStatus`
  - `parseStatus`
  - `importTotal`
  - `duplicateCount`
  - `skippedCount`
  - `failureRows[]`
  - `failedFileId`
  - `failedDownloadUrl`
  - `codeInventoryUrl`
  - `traceId`
  - `nextActions[]`
- `failureRows[]` 行级字段：
  - `rowNo`
  - `couponCode`
  - `externalCouponNo`
  - `failureCode`
  - `failureReason`
  - `errorMessage`
  - `canRetry`
  - `rawData`
- 数据行为：
  - 空行只计入 `skippedCount`
  - 重复券码进入 `failureRows[]`，`failureCode=ADMIN_THIRD_PARTY_COUPON_CODE_DUPLICATED`
  - 无券码行进入 `failureRows[]`，`failureCode=ADMIN_THIRD_PARTY_COUPON_CODE_REQUIRED`
  - 成功入库券码仍固定按 `codeStatus=available`

## 前端改造

- 是否需要改造：是
- 改造点：
  - 三方券批次上传从 JSON 行数组切到 `multipart/form-data`
  - 上传成功后读取后端返回的 `uploadRecordId/importTaskId/fileId/fileHash/duplicateCount/skippedCount/failureRows[]/failedDownloadUrl`
- 兼容策略：
  - 旧 JSON 行数组路径继续可用
  - 旧前端即使误传系统字段，后端也会直接忽略

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=ThirdPartyCouponAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
  - 部署脚本内 `127.0.0.1:8086/actuator/health` -> `{"groups":["liveness","readiness"],"status":"UP"}`
- UAT 外部探针：
  - 匿名 `GET /api/admin-config/marketing/third-party-coupons?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/third-party-coupons/tpc-smoke/batches` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/third-party-coupons/tpc-smoke/batches:upload` -> `401 ADMIN_AUTH_TOKEN_MISSING`

## 备注

- 这次只补齐管理端三方券批次的文件上传解析和请求边界，不涉及供应商 API 直连，也不改变小程序、CRM 券资产或订单可用券链路。
