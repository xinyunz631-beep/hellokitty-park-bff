# 管理后台订单生命周期和退款快照补齐

- 日期：2026-06-09
- 影响端：后端管理平台
- 模块：订单中心
- 涉及服务：`hellokitty-park-admin-config-service`

## 背景

前端订单中心契约要求订单列表和详情支持完整订单生命周期：

- `orderStatus`: `pendingPayment/paid/fulfilling/fulfilled/cancelled/refunding/refunded/closed`
- `paymentStatus`: `unpaid/paid/refunding/refunded`
- `paymentSnapshot.refundStatus`: `none/pending/processing/succeeded/failed`

此前管理后台订单查询只显式映射 `PENDING_PAYMENT/PAID/CANCELED/CLOSED`，其他生命周期状态会兜底成 `paid`，退款金额和退款快照也未读取真实退款表。

## 变化

- `GET /api/admin-config/orders`
- `GET /api/admin-config/orders/{id}`

后端现在：

- 通过 `V25__extend_admin_order_lifecycle_schema.sql` 幂等补齐 `park_order.pay_no`、`park_order.refund_status` 和 `park_order_refund`，保证只发布 admin-config 时订单中心查询不依赖外部迁移状态。
- 从 `park_order.order_status/refund_status` 映射完整前端订单状态。
- `orderStatus` 筛选支持 `fulfilling/fulfilled/refunding/refunded`。
- `paymentStatus` 根据退款状态返回 `refunding/refunded`。
- `paymentSnapshot.paymentNo` 读取 `park_order.pay_no`。
- `amount.refundAmount` 聚合 `park_order_refund.refund_amount_cent`。
- `paymentSnapshot.refundNo` 优先返回支付退款号 `pay_refund_no`，缺省回退业务退款号 `refund_no`。
- `paymentSnapshot.refundStatus` 输出 `none/pending/processing/succeeded/failed`。

## 前端影响

- 前端可直接依赖后端订单生命周期字段，不需要把未知状态兜底为 `paid`。
- 退款中、已退款订单可通过 `orderStatus=refunding/refunded` 筛选。
- 订单详情中的支付退款快照可用于退款售后页和订单详情页展示。

## 验证计划

- 本地执行 `OrderAdminRepositoryTest` 覆盖退款快照和退款金额映射。
- 本地执行 admin-config compile。
- 发布 UAT 后使用登录态验证订单列表、详情和 `orderStatus=refunding/refunded` 筛选。
- 若 UAT 无真实退款订单，由【实业部】业务运营攻城狮准备非生产 mock/演示数据后复验。
