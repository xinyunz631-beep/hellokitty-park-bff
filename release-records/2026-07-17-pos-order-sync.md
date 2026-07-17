# 申达 POS 销售/退货成交同步 park_order

## 问题

- 申达 POS 走旧 mobileapi 协议成交后只写 `thirdparty_pos_mobile_order`（幂等和退货匹配用），`park_order` 没有记录，管理端订单明细列表看不到线下 POS 单。
- POS 退货同样只写 `thirdparty_pos_mobile_return`，统一订单域无法体现退款。

## 变更

- `hellokitty-park-common` 新增 MQ 消息：`PosSaleConfirmedMessage`、`PosReturnConfirmedMessage`。
- thirdparty-service：
  - 新增 `PosOrderSyncPublisher`，向 `hellokitty.order.exchange` 发布 `order.pos.sale.confirmed` / `order.pos.return.confirmed`（路由键见 `docs/nacos/hellokitty-park-thirdparty-service.yaml` 的 `hellokitty.thirdparty.mq.*`）。
  - 发布点：`confirmNewOrder` 落库后、普通退货 `confirmNewReturn` 落库后、深大礼品券退货任务续跑完成后。
  - 发布失败只告警不阻断 POS 收银；原单在 `thirdparty_pos_mobile_order` 可重放。
- order-service：
  - `OrderRabbitConfiguration` 新增 `hellokitty.order.pos-sale.queue` / `hellokitty.order.pos-return.queue`，显式接 DLX/DLQ，失败消息可人工重放。
  - 新增 `PosOrderSyncListener` 消费消息。
  - `UnifiedOrderService.recordOfflinePosSale`：按 POS `billNum` 直插 `park_order`（`order_no=billNum`、`channel='OFFLINE'`、`payment_channel='POS'`、`pay_no='BYPASSPOS'+billNum`），经既有 `updatePaid`/`updateStatus` 落到 `PAID`→`FULFILLED`，写状态事件、明细和一条 `OFFLINE_POS/SHENDA_POS` 履约行；不触发库存锁、促销和支付网关（POS 链路已完成）。
  - `UnifiedOrderService.recordOfflinePosReturn`：按 `refund_no='POSRET'+returnId` 幂等插 `park_order_refund` 并置 `SUCCESS`（`updateRefund` 自动写 `completed_at`），整退 → `REFUNDED`，部分退 → `PART_REFUNDED`；`pay_no` 为 BYPASS 前缀，退款链路天然跳过支付网关。
  - 幂等：销售按 `order_no` 查重跳过，退货按 `refund_no` 查重跳过；原单未同步时退货消息进 DLQ 待重放。

## 金额口径

- 销售：`original_amount_cent`=POS 商品原价、`discount_amount_cent`=优惠、`payable_amount_cent`=现金+K币+活动币应付合计；K币/活动币/现金拆分和 `checkOutPaymentId` 存 `context_payload`。
- 退货：`refund_amount_cent`=POS 实际退货金额（含券摊销），K币退回额存 `thirdparty_payload`。

## 兼容性

- 仅新增消息、队列和消费逻辑，不改既有订单创建/支付/退款链路。
- 未新增数据库字段或迁移；`order_no` 复用 POS `billNum`（长度>64 拒绝并进 DLQ）。
- 存量 `thirdparty_pos_mobile_order` 7 单（2026-07-16 起）部署后按同一消息口径重放回填。

## 验证

- `PosMobileApiServiceTest`：新增 `confirmOrderPublishesPosSaleConfirmedEvent`、`confirmReturnGoodsPublishesPosReturnConfirmedEvent`，原有用例全部通过。
- 干净临时 worktree：`mvn -q -DskipTests -pl hellokitty-park-common,hellokitty-park-thirdparty-service,hellokitty-park-order-service -am compile` 通过。
- `git diff --check` 通过；`hellokitty-park-common` 下无 `com.example.hellokitty.thirdparty` 包，无 `thirdparty-api` 依赖。

## 发布模块

- `hellokitty-park-common`
- `hellokitty-park-thirdparty-service`
- `hellokitty-park-order-service`
