# 智游宝主动查询不再自动退款

## 基本信息

- 日期：2026-07-21
- 影响端：小程序、hkp-mp、后端管理平台
- 变更类型：退款触发条件收紧 / 无新增路径
- 关联订单样例：`TKT202607210954404129J222H`

## 变更摘要

智游宝 `QUERY_ORDER` 主动查询即使看到 `returnNum` 增加或推算出 `RETREAT_SUCCESS`，也只同步履约状态，**不再自动审核售后、不再发起微信支付退款**。

只有智游宝**真实推送回调**进入 `TICKET_RETURN` 时，才继续走“自动审核并通过后支付退款”。

## 接口影响

| 方法 | Path | 变更 |
| --- | --- | --- |
| GET | `/api/bff/orders/{orderNo}`、`/detail`、`/status-snapshot` | 主动查询仍可同步核销/退票状态字段，但不会因查询结果直接变成已退款到账 |
| 内部 | 智游宝订单状态回调处理 | `source=ACTIVE_QUERY` 跳过 `autoApproveAndRefund`；真实回调不受影响 |

## 前端动作

- 小程序退款申请仍先进入待审核；不要把“查询到 returnNum”当成已退款成功。
- 真正到账仍以订单 `REFUNDED` / 支付退款成功事实为准。

## 发布与验证

- 需发布：`order`
- 定向：`zhiyoubaoActiveQueryReturnShouldNotAutoRefund`、`zhiyoubaoReturnCallbackShouldAutoApproveApplicationAndRefundWithZhiyoubaoSource`
