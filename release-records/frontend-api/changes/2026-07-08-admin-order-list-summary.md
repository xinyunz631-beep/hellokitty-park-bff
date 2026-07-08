# 管理端订单查询返回订单汇总

## 基本信息

- 日期：2026-07-08
- 分支：uat
- 提交：待提交
- 发布环境：待发布
- 影响端：后端管理平台、hkp-admin
- 变更类型：响应字段新增 / 统计口径修正

## 变更摘要

管理端订单查询接口在分页列表外新增 `summary`，按当前筛选条件全量统计订单汇总、实付汇总、退款中汇总、风险汇总和已履约汇总，前端不再从当前页 `list` 计算顶部统计卡。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/admin-config/orders` | 仅返回 `total/list/page/current/pageSize`，前端只能按当前页 `list` 自行统计 | 顶层新增 `summary`，与同一筛选条件的全量结果一致，不受分页影响 | 订单查询页顶部统计卡读取 `data.summary`，文案改为“订单汇总/实付汇总/退款中汇总/风险汇总/已履约汇总” |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无

## 响应变化

- 新增字段：
  - `summary.orderCount`：当前筛选条件下订单总数
  - `summary.paidAmountCent`：当前筛选条件下已支付、退款中、已退款订单的应付金额合计，单位分
  - `summary.refundingCount`：当前筛选条件下 `orderStatus=refunding` 的订单数
  - `summary.riskCount`：当前筛选条件下履约异常或存在订单风险标签的订单数
  - `summary.fulfilledCount`：当前筛选条件下 `orderStatus=fulfilled` 的订单数
- 删除字段：无
- 业务码/错误码：无
- 数据行为：`summary` 复用 `keyword/businessType/orderStatus/channel/startAt/endAt` 和当前后台账号业态权限过滤，不使用分页 `LIMIT/OFFSET`。

## 前端改造

- 是否需要改造：是
- 改造点：
  - `hkp-admin` 订单查询页顶部统计卡改读 `fetchOrderRecords()` 返回的 `summary`
  - 删除从当前页 `records` 聚合统计卡的逻辑
  - 卡片标题改为“订单汇总/实付汇总/退款中汇总/风险汇总/已履约汇总”
- 兼容策略：若后端暂未发布 `summary`，前端兜底显示 0，不再回退到当前页统计，避免误导。

## 验证记录

- 环境：本地待验证
- 请求：`GET /api/admin-config/orders?startAt=2026-07-08+00:00&endAt=2026-07-08+23:59&current=1&page=1&pageSize=10&size=10`
- 结果：待发布后验证第一页 `list.length=10` 时 `summary.orderCount` 仍等于筛选总数，例如 12
- 备注：发布模块为 `admin-config` 和 `hkp-admin`。
