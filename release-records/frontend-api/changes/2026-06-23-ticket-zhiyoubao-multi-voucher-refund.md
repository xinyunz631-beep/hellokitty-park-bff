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

- `POST /api/bff/orders/{orderNo}/refunds` 对智游宝票务订单会按本地已落库的每张子票号分别计算可退数量。
- 每张子票的 `returnNum` 按 `totalNum - usedNum` 计算。
- 同一订单下多张子票会优先调用智游宝批量退票；智游宝批量退票交易返回 `1015/其他错误` 时，后端自动降级为逐张单笔退票。
- 若重试前或重试失败后查询智游宝订单，发现返回的 `<returnNum>` 已覆盖本次应退票数，后端将视为供应商侧已完成退票，继续推进本地退款和微信退款，避免重复退票报错阻断订单清理。
- 单张票或旧聚合票仍兼容原单笔退票逻辑。

## 前端影响

- 前端不需要新增字段或改请求。
- 继续按原逻辑调用退款接口并展示结果即可。

## 验证

- 本地新增 `UnifiedOrderServiceTest.refundShouldTreatZhiyoubaoAlreadyReturnedAsSuccess`。
- 本地新增 `UnifiedOrderServiceTest.refundShouldFallbackSingleReturnEachZhiyoubaoVoucherWhenBatchRejected`。
- 本地验证：`~/.local/bin/mvn -q -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过。
- UAT 查询确认 `TKT20260623024805F5C79B1B` 对应两张智游宝子票均已返回 `<returnNum>1</returnNum>`。
- UAT 发布：待提交发布后回填。
- UAT 问题订单退款回归：待发布后回填。
