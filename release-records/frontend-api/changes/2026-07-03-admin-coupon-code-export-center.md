# 管理端券码批次导出接入下载中心

- 日期：2026-07-03
- 影响端：后端管理平台、hkp-admin
- 类型：新增导出对象、筛选口径补齐、无新增路径
- 前端来源：`hkp-admin@feature/admin-business-platform:docs/codex/admin-api-requirements/coupon-code-batch-export-2026-07-03.md`

## 涉及接口

| 端 | 方法 | 路径 | 变化 |
| --- | --- | --- | --- |
| 后端管理平台 | GET | `/api/admin-config/export-center/options` | 新增 `bizDomain=coupon`、`exportObject=couponCode`、`label=券码清单`，返回券码清单可导出字段 |
| 后端管理平台 | POST | `/api/admin-config/export-center/estimate` | 支持预估 `couponCode` 当前筛选匹配数量和敏感字段提示 |
| 后端管理平台 | POST | `/api/admin-config/export-center/tasks` | 支持创建 `couponCode` 异步导出任务，进入统一下载中心 |
| 后端管理平台 | GET | `/api/admin-config/marketing/coupon-codes` | 列表筛选补齐并作为导出同源查询 |

## 请求示例

批次详情“导出本批券码”只需要传批次筛选，不读取浏览器当前页：

```json
{
  "bizDomain": "coupon",
  "exportObject": "couponCode",
  "taskName": "券码批次-batch_family_center_001",
  "exportFormat": "xlsx",
  "filters": {
    "batchId": "batch_family_center_001"
  },
  "columns": [
    "exchangeCode",
    "couponNo",
    "legacyExchangeCode",
    "externalCouponNo",
    "couponTemplateName",
    "batchTitle",
    "codeType",
    "codeStatus",
    "exchangeStatus",
    "exchangeMemberPhone",
    "exchangeUsedAt",
    "issuedCouponNo"
  ]
}
```

## 后端行为

- `GET /api/admin-config/export-center/options?exportObject=couponCode` 返回 `exchangeCode/couponNo/legacyExchangeCode/externalCouponNo/couponPassword/couponTemplateId/couponTemplateName/couponType/batchId/batchTitle/codeType/codeStatus/exchangeStatus/memberNo/memberName/memberPhone/exchangeMemberNo/exchangeMemberName/exchangeMemberPhone/exchangeUsedAt/issuedCouponNo/issuedCouponNos/issueSource/issueSceneName/activityId/issueTaskId/importBatchNo/providerName/externalBatchNo/expiredAt/orderNo/storeName/syncStatus/riskTags`。
- `POST /api/admin-config/export-center/tasks` 创建通用 `admin_export_center_task`，任务列表和详情返回 `bizDomain=coupon`、`sourceModule=admin-export-center`、`exportObject=couponCode`。
- 导出文件按请求 `columns` 顺序生成；未传字段时使用券码清单默认字段。
- `exchangeCode` 导出值优先使用 `exchangeCodeDisplay`，没有展示值时回退 `exchangeCode`。
- `GET /api/admin-config/marketing/coupon-codes` 和导出中心同源支持 `keyword/publishStatus/codeType/codeStatus/couponTemplateId/batchId/exchangeStatus/issueTaskId/activityId/memberNo/memberPhone/exchangeMemberNo/exchangeMemberPhone/importBatchNo/providerName/externalBatchNo`。
- 批次详情导出传 `filters.batchId` 时后端会导出该批次最多 50000 条券码，不受列表页 200 条分页上限影响。

## 前端建议

- hkp-admin 不再本地拼 CSV 或 mock 下载链接，直接使用统一下载中心三接口：`options` 取字段、`estimate` 取数量、`tasks` 创建任务。
- 批次详情页“导出本批券码”只传 `filters.batchId`，不要把当前页分页参数带入导出筛选。
- 导出任务创建成功后继续沿用下载中心轮询、下载和失败重试逻辑。

## 发布和验证

- 待发布模块：`admin-config`。
- 本地验证：`~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests -Dcode.quality.skip=true compile` 通过。
