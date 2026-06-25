# 管理端订单列表查询时间窗限制

- 日期：2026-06-26
- 影响端：后端管理平台、hkp-admin
- 影响接口：`GET /api/admin-config/orders`
- 类型：行为修复 / 默认过滤收口 / 错误码补齐

## 背景

生产订单量按 1000 万规模评估时，管理端订单列表不能允许无时间范围扫全量 `park_order`。该接口支持 `keyword` 模糊搜索，若不限制时间窗，会放大慢查询和数据库压力风险。

## 行为变更

- 不传 `startAt/endAt` 时，后端默认查询最近 7 天订单。
- 只传 `startAt` 或只传 `endAt` 时，后端自动补齐 7 天时间窗。
- 任意请求最大查询跨度为 31 天。
- 超过 31 天返回业务错误 `ADMIN_ORDER_TIME_RANGE_TOO_LARGE`。
- `endAt` 继续按分钟包含处理，仓储层转为 `< endAt + 1 minute`。
- 订单详情 `GET /api/admin-config/orders/{id}` 不受该时间窗限制，旧订单精确查询应使用订单号或数据库 id 走详情接口。

## 前端影响

- 订单列表日期控件建议默认最近 7 天。
- 用户清空日期后，实际返回最近 7 天，不再返回全量历史订单。
- 需要查询超过 31 天时，前端应提示用户缩小时间范围。
- 已知旧订单号定位场景，不应依赖列表跨长时间段模糊搜索，改用详情接口。

## 鉴权和签名

- 未新增路径，管理端鉴权仍由 admin gateway / console 权限层执行。
- 未改变小程序 JWT 或 BFF 签名规则。

## 验证

- 本地 `OrderAdminRepositoryTest#orders*` 通过，覆盖分钟包含、默认最近 7 天、超过 31 天返回 `ADMIN_ORDER_TIME_RANGE_TOO_LARGE`。
- 本地 `admin-config -am compile` 通过。
- 完整 `OrderAdminRepositoryTest` 当前存在既有非本次失败 `addRemarkRejectsTagsWithoutStorage`，期望 `ADMIN_ORDER_REMARK_TAGS_STORAGE_REQUIRED`，实际 `ADMIN_ORDER_NOT_FOUND`。
- 待发布 `admin-config` 后补生产验证。
