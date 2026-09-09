# 管理端券码批次台账改为一次汇总，列表单页最大 5000

日期：2026-09-09

## 背景

点「台账」时前端按 `size=200` 循环拉全量券码再本地分组。5000 张会打出 25+ 次 `GET /coupon-codes`，后端还把 `size` 卡在 200，前端把分页调大也无效。

## 变更

| 端 | 方法 | 路径 | 说明 |
| --- | --- | --- | --- |
| 后端管理平台 | GET | `/api/admin-config/marketing/coupon-codes/batch-ledgers` | 新增；按 `importBatchNo`（无批次号则 `batchId-codeType`）聚合总量/未分配/已核销/异常 |
| 后端管理平台 | GET | `/api/admin-config/marketing/coupon-codes` | `size/pageSize` 最大从 200 提到 5000，默认仍 20 |

台账响应字段：`batchKey/importBatchNo/batchName/codeType/couponTemplateName/batchId/batchTitle/exportTotal/redeemedCount/unassignedCount/abnormalCount/usedRate/createdAt/operator`。异常张数口径为 `locked/syncFailed/voided`。

## 前端影响

- 券码管理「台账」弹窗改为一次请求 `GET /coupon-codes/batch-ledgers`，不要再 `page=1..N&size=200` 扫全表。
- 「明细」按 `importBatchNo`（或 `batchId`）拉该批券码，可传 `size=5000`。
- 普通券码列表默认分页不变。

## 验证

- 打开台账只应看到 1 次 `batch-ledgers`，不应再刷十几页 `coupon-codes`。
- `GET /coupon-codes?page=1&size=5000` 不再被截成 200。
- 本地 `MarketingAdminRepositoryTest`：`couponCodesAcceptsPageSizeUpTo5000`、`couponCodeBatchLedgersMapsAggregatedRows`。
