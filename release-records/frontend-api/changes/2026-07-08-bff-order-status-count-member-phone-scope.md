# 小程序订单统计按当前会员手机号收口

## 基本信息

- 日期：2026-07-08
- 分支：uat
- 提交：未提交
- 发布环境：未发布；生产只读数据已复核
- 影响端：小程序、hkp-mp
- 变更类型：行为变更、无字段变更

## 变更摘要

订单中心统计、分页和售后列表按当前登录身份收口：同 openId 的非会员订单始终跟随当前用户，会员订单按会员号/会员手机号补齐，退款/售后只统计真实退款或售后状态；未支付关闭/取消单和 `BYPASS_` 占位支付关闭单不再进入当前会员订单范围，真实已支付取消单保留。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/orders/status-counts` | `aftersale` 角标包含 `CANCELED/CANCELLED/CLOSED`；会员登录后部分同 openId 的登录前非会员订单可能因手机号不一致丢失 | `aftersale` 仅包含退款/售后状态；同 openId 非会员订单不再按手机号过滤；未支付关闭/取消单不计入全部 | 无需改造 |
| GET | `/api/bff/orders/page` | `status=aftersale` 可返回已关闭订单；会员登录后部分同 openId 的登录前非会员订单可能因手机号不一致丢失 | `status=aftersale` 只返回退款/售后订单；同 openId 非会员订单始终保留，会员订单按会员号/会员手机号补齐；`BYPASS_` 占位支付关闭单不展示 | 无需改造 |
| GET | `/api/bff/orders/aftersales` | 售后列表状态集合包含已取消/已关闭订单 | 售后列表只展示真实退款/售后订单 | 无需改造 |
| GET | `/api/order/orders`、`/api/order/orders/aggregate-counts` | 内部订单查询和聚合沿用宽松售后状态集合 | 内部查询和聚合统一使用退款/售后状态集合，会员手机号口径一致 | 无需改造 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：无
- 数据行为：
  - `退款/售后` 角标不再统计 `CANCELED/CANCELLED/CLOSED`。
  - 当前会员登录后，同 openId 的非会员订单不再按 `contactPhone` 过滤，登录前下单记录继续展示。
  - 会员订单仍按 `memberNo/memberPhone/contactPhone` 兜底补齐；老会员历史导入订单按 `LEGACY_IMPORT + legacyImported + contactPhone` 补齐。
  - `CANCELED/CANCELLED/CLOSED` 只有同时具备 `paidAt`、真实 `paymentChannel`、真实 `payNo`，且 `payNo` 不是 `BYPASS_` 占位号时才保留；未支付关闭单过滤，真实已支付取消单不误删。
  - 以生产会员 `15366055126` 只读复算，新口径为：全部 42 单、退款/售后 38 单 `¥4,772.17`、履约/完成/已使用 4 单 `¥1,625.05`；其中同 openId 非会员订单 34 单。

## 前端改造

- 是否需要改造：否
- 改造点：无
- 兼容策略：前端继续使用现有 `statusCounts/tabCounts/sceneCounts/tabs` 字段和分页参数。

## 验证记录

- 环境：本地单测、生产只读 PostgreSQL
- 请求：按会员手机号 `15366055126` 复算订单可见范围和状态桶
- 结果：全部 42 单，退款/售后 38 单 `¥4,772.17`，履约/完成/已使用 4 单 `¥1,625.05`；同 openId 非会员订单 34 单保留，`BYPASS_` 占位支付关闭单被过滤
- 备注：待发布 `order,bff` 后复验小程序 `/api/bff/orders/status-counts?sceneType=ALL` 和 `status=aftersale` 分页
