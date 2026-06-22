# 管理后台酒店房态批量处理、可售校验和审计日志补齐

## 基本信息

- 日期：2026-06-22
- 分支：`uat`
- 提交：`eaef2c6`
- 影响端：后端管理平台、hkp-admin
- 变更类型：接口新增 / 行为补齐 / 审计落库

## 变更摘要

本次补齐酒店中心当前还缺的三块后台能力：

1. 新增房态批量处理接口，后端直接按日期范围、星期、房型和价规展开批量保存，不再要求前端循环调单日更新。
2. 新增真实房态审计日志接口，后台直接读取审计表，不再要求前端拿当前库存行本地拼假日志。
3. 新增后端可售校验接口，后台按日期库存、停售、关到关离和价规状态返回可售结果和限制标签，不再要求前端本地试算。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| `POST` | `/api/admin-config/hotel/inventory/batch` | 无 | 新增批量房态处理接口，返回 `affectedDays/affectedItems/batchNo/warnings[]` | `services/hotel.ts` 可直接切到后端批量接口，删除前端循环查日历 + 单日更新的临时兜底 |
| `GET` | `/api/admin-config/hotel/inventory/audit` | 无 | 新增真实房态日志接口，返回 `auditId/bizObject/beforeText/afterText/operator/operatedAt` | 房态日志页可直接改读后端真实日志，不再拼接假记录 |
| `POST` | `/api/admin-config/hotel/inventory/saleability-check` | 无 | 新增后端可售校验接口，返回 `available/unavailableReason/totalAmount/nights[]` | 校验可售弹窗可直接提交后台，不再本地计算库存和限制标签 |

## 请求与响应要点

- `HotelInventoryBatchUpdateRequest`
  - 请求字段与 `hkp-admin` 当前批量房态表单一致：`hotelId/roomTypeIds/ratePlanIds/startDate/endDate/weekdays/priceMode/price/marketPriceMode/marketPrice/stockMode/totalStock/saleStatus/stopSell/closedToArrival/closedToDeparture/minLos/maxLos/remark/operator`
  - `priceMode` 支持 `keep/set/increase/decrease`
  - `marketPriceMode` 支持 `keep/set/clear`
  - `stockMode` 支持 `keep/set/increase/decrease`
- `HotelInventoryAuditLogView`
  - 返回 `auditId/batchNo/inventoryId/date/bizObject/action/beforeText/afterText/operator/operatedAt/remark`
  - `bizObject` 已组装为 `酒店 / 房型 / 价规 / 日期`
- `HotelInventorySaleabilityCheckView`
  - 返回 `available/unavailableReason/roomCount/nightCount/totalAmount/minAvailableStock/nights[]`
  - `nights[]` 每晚包含 `date/price/availableStock/totalStock/saleStatus/restrictionTags/missingInventory`

## 前端注意

- 当前 `hkp-admin` 已经用真实库存查询 + 单日更新接口在前端本地兜底批量处理；本次后端补齐后，可以直接切走这层临时组合逻辑。
- 房态日志页当前是用库存列表映射假日志；接入新接口后，日志编号、动作、前后快照和备注都应以后台真实审计数据为准。
- 可售校验接口当前是后台管理平台接口，必须继续使用控制台 `Authorization: Bearer <accessToken>`，不适用小程序 JWT。

## 本地验证

- `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
- `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=HotelAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `rg -n "JdbcTemplate|@Select|@Insert|@Update|@Delete|SELECT |INSERT |UPDATE |DELETE |FROM |WHERE |JOIN |ON CONFLICT|queryFor" hellokitty-park-admin-config-service/src/main/java/com/example/hellokitty/adminconfig/{controller,service,repository,mapper}`

## 发布记录

- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config`。
- 服务端构建 `hellokitty-park-admin-config-service` 成功，`hellokitty-admin-config` 已重启并在 8086 健康检查返回 `UP`。
- 外部 `GET /bff/actuator/health` 返回 `200 UP`，`traceId=d16f4d995c8b4f629eecc13103b02eed`。
- 外部 `GET /api/admin-config/status` 返回 `200 success=true`，`traceId=9d0dc652d6664c78b4c2269ed4a049ce`。
- 匿名 `GET /api/admin-config/hotel/inventory/audit?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，`traceId=2de9d3f40fbd48bc844242136b0b157e`。
- 匿名 `POST /api/admin-config/hotel/inventory/saleability-check` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，`traceId=d97bf1e8e5d64f89a296f5e5269db077`，说明新路由已在线且控制台鉴权链正常。
