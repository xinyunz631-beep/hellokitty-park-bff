# 深大商城库存同步告警明细

## 基本信息

- 日期：2026-07-06
- 分支：uat -> prod
- 提交：待提交
- 发布环境：PROD
- 影响端：调度任务、飞书告警
- 变更类型：行为变更 / 响应字段调整

## 变更摘要

深大商城库存同步不再统计 H5 销量，只保留商城库存同步结果，并在告警摘要里展示库存更新商品和新入库商品。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/xxl-job/shenda/mall-inventory/sync` | 结果里包含 `h5Sales*` 销量统计字段 | 结果移除 `h5Sales*`，新增 `mallInsertedItems`、`mallUpdatedItems` 商品明细 | 前端无需改造；告警查看按新字段读 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无

## 响应变化

- 新增字段：`mallInsertedItems[]`、`mallUpdatedItems[]`，包含 `productCode/goodsName/stock`
- 删除字段：`h5SalesSource`、`h5SalesFetchedCount`、`h5SalesMatchedCount`、`h5SalesUpdatedCount`、`h5SalesSkippedCount`
- 业务码/错误码：无
- 数据行为：`mallUpdatedCount` 只统计实际发生库存快照更新的商城商品；新增入库商品单独计入 `mallInsertedCount/mallInsertedItems`

## 前端改造

- 是否需要改造：否
- 改造点：无
- 兼容策略：飞书告警摘要已按新字段格式化为可读商品行

## 验证记录

- 环境：本地
- 请求：`mvn -q -pl hellokitty-park-xxl-job-service -am test`
- 结果：通过
- 备注：已覆盖 H5 字段不再出现、库存更新商品明细、新入库商品明细和飞书卡片渲染
