# 小程序售后提交错误收口和退款终态同步

- 日期：2026-06-26
- 影响端：小程序、hkp-mp
- 类型：行为修复/错误码收口/无新增路径
- 涉及接口：
  - `POST /api/bff/orders/{orderNo}/aftersales`
  - `GET /api/bff/orders/{orderNo}`
  - `GET /api/bff/orders/{orderNo}/detail`
  - `GET /api/bff/orders/{orderNo}/status-snapshot`
  - `GET /api/bff/orders/{orderNo}/aftersales/progress`

## 背景

- 小程序商城售后提交直接调用 order-service 退款接口；当下游 Feign 调用失败时，BFF 售后接口未做异常收口，前端会看到 `INTERNAL_ERROR`。
- 订单退款发起后，如果微信支付退款初始返回 `PROCESSING`，order-service 会把主单置为 `REFUNDING`；之后即使用户已实际到账，订单详情和售后进度也不会主动查询 pay-service 的退款终态。

## 变更

- `POST /api/bff/orders/{orderNo}/aftersales` 捕获下游退款 Feign 异常，统一返回业务错误 `BFF_ORDER_AFTERSALE_SUBMIT_FAILED` 和下游可读文案。
- order-service 在订单详情和状态快照读路径发现本地仍为 `REFUNDING/PROCESSING` 时，会调用 pay-service `GET /api/pay/refunds/{refundNo}` 主动查询支付退款状态。
- 若支付退款已 `SUCCESS/SUCCEEDED`，order-service 会同步 `park_order_refund=SUCCESS`，主单推进到 `REFUNDED/PART_REFUNDED`，并继续执行库存关闭、票务履约关闭、券返还和必要的深大退款上报补偿。

## 前端影响

- 前端不需要新增字段或改路径。
- 商城售后提交失败时按 `BFF_ORDER_AFTERSALE_SUBMIT_FAILED` 展示业务错误，不应再展示通用 500。
- 用户已到账但本地仍显示退款中时，刷新详情、售后进度或状态快照会触发后端补查并返回已退款终态。

## 验证

- 本地新增 `BffOrderAftersaleServiceTest#submitShouldWrapOrderRefundFeignFailureAsBusinessError`。
- 本地新增 `UnifiedOrderServiceTest#statusSnapshotShouldSyncProcessingRefundWhenPayRefundSucceeded`。
- 待发布 `bff,order` 后，用 UAT 订单 `TKT20260626011508CCEE1FA8` 和 `MAL2026062601003176B4B176` 回归。
