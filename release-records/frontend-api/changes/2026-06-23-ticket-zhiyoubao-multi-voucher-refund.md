# 小程序智游宝一单多码退票修复

- 日期：2026-06-23
- 影响端：小程序、hkp-mp
- 类型：行为修复、无新增路径、无字段变化

## 背景

智游宝票务订单已支持购买数量大于 1 时按单张票生成多个子订单和多条 `ticketVouchers[]`。退款时旧逻辑仍只取第一张智游宝子票，却把订单总数量作为 `returnNum` 传给智游宝。

UAT 问题订单 `TKT20260623024805F5C79B1B` 有两张票：

- `TKT20260623024805F5C79B1B-1-1`
- `TKT20260623024805F5C79B1B-1-2`

旧请求对第一张子票传 `returnNum=2`，智游宝返回 `失败: 没有足够的退票数量`。

## 变更

- `POST /api/bff/orders/{orderNo}/refunds` 对智游宝票务订单会先用本地外部订单号查询智游宝订单。
- 后端读取智游宝返回的内部退票 `orderCode`，并按该内部号聚合退票。
- 每张子票的 `returnNum` 按 `totalNum - usedNum` 计算。
- 同一智游宝订单下的多张子票会合并成一条退票，`returnNum` 为各票剩余可退次数之和。
- 缺内部 `orderCode` 时按本地子票拆分；智游宝批量退票交易返回 `1015/其他错误` 时，后端自动降级为逐张单笔退票。
- 单张票或旧聚合票仍兼容原单笔退票逻辑。

## 前端影响

- 前端不需要新增字段或改请求。
- 继续按原逻辑调用退款接口并展示结果即可。

## 验证

- 本地新增 `UnifiedOrderServiceTest.refundShouldAggregateZhiyoubaoParentOrderCodeForMultiTicketOrder`。
- 本地新增 `UnifiedOrderServiceTest.refundShouldFallbackSingleReturnEachZhiyoubaoVoucherWhenBatchRejected`。
- 本地验证：`~/.local/bin/mvn -q -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过。
- UAT 查询确认 `TKT20260623024805F5C79B1B` 对应智游宝内部退票 `orderCode=20260623102009161647`。
- UAT 发布：待提交发布后回填。
- UAT 问题订单退款回归：待发布后回填。
