# 票务商品支持当日票类型

## 基本信息

- 日期：2026-07-08
- 分支：uat
- 提交：见本次提交
- 发布环境：生产
- 影响端：后端管理平台 / 小程序
- 变更类型：字段变更 / 行为变更

## 变更摘要

票务商品 `productType` 新增 `sameDay`，用于将“当日票”和非当天普通门票分开运营和筛选。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET/POST/PUT | `/api/admin-config/ticket/products` | `productType` 不支持 `sameDay` | `productType=sameDay` 合法，展示含义为“当日票” | hkp-admin 需在类型枚举中加入 `sameDay: 当日票` |
| GET | `/api/bff/tickets/products` | 当日票无法通过类型字段表达 | 可返回 `productType=sameDay` 的当日票商品 | 小程序仅需兼容透传字段，无需新增入参 |

## 请求变化

- 新增字段：无。
- 删除字段：无。
- 必填变化：无。
- Header/鉴权变化：无。

## 响应变化

- 新增字段：无。
- 删除字段：无。
- 业务码/错误码：无。
- 数据行为：`TicketProductView.productType` / 小程序票务商品 `productType` 可能返回新增枚举值 `sameDay`。

## 前端改造

- 是否需要改造：需要。
- 改造点：hkp-admin `TicketProductType` 和 `TICKET_PRODUCT_TYPE_LABELS` 增加 `sameDay: 当日票`。
- 兼容策略：未升级前端时后端仍返回字符串，旧前端可能无法显示中文标签。

## 验证记录

- 环境：本地。
- 请求：`mvn -q -pl hellokitty-park-order-service -am -Dtest=TicketRuntimeProductTypeContractTest,AdminTicketProductTypeMigrationContractTest -Dsurefire.failIfNoSpecifiedTests=false test`；`corepack yarn --ignore-engines typecheck`。
- 结果：后端目标测试通过；hkp-admin 类型检查通过。
- 备注：不包含生产发布动作。
