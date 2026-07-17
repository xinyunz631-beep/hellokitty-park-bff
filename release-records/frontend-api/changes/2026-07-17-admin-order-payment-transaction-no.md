# 管理端订单详情回填微信交易流水号

## 基本信息

- 日期：2026-07-17
- 分支：fix/admin-order-transaction-no
- 提交：dd965323
- 发布环境：uat -> prod
- 影响端：后端管理平台 / hkp-admin
- 变更类型：字段补齐 / 行为修复

## 变更摘要

订单详情 `paymentSnapshot.transactionNo` 不再固定返回空，改为读取支付库 `pay_payment_record.channel_trade_no`，控制台“交易流水”可展示微信/支付宝渠道交易号。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/admin-config/orders/{id}` | `paymentSnapshot.transactionNo` 恒为 `null` | 有支付流水时返回渠道交易号 | 无需改字段；刷新详情即可显示 |

## 请求变化

- 无

## 响应变化

- 数据行为：`paymentSnapshot.transactionNo` 优先按订单 `pay_no` 关联 `pay_payment_record`，否则按 `order_no`；仅返回非空 `channel_trade_no`
- 无新增/删除字段名

## 前端改造

- 是否需要改造：否
- 改造点：无；已有 `paymentSnapshot.transactionNo` 展示
- 兼容策略：无流水时继续显示 `-`

## 验证

- 本地：`OrderAdminRepositoryTest#orderMapsRefundSnapshotAndAmount`、`OrderAdminMapperXmlTest#orderDetailShouldJoinPayPaymentRecordChannelTradeNo`、`admin-config` compile
- 发布后：打开 `TKT202607161921413269J222V`，交易流水应显示 `4200003140202607169036357052`
