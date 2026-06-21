# 小程序订单确认收货与状态快照接口

日期：2026-06-22

## 影响范围

- 小程序 BFF：
  - `POST /api/bff/orders/{orderNo}/confirm-receive`
  - `GET /api/bff/orders/{orderNo}/status-snapshot`

## 变更内容

### 新增订单确认收货接口

- 新增：
  - `POST /api/bff/orders/{orderNo}/confirm-receive`
- 鉴权要求：
  - 只要求登录态
  - 不要求 `X-Timestamp/X-Nonce/X-Body-Sha256/X-Signature`
- 请求体：

```json
{
  "receivedAt": "2026-06-22T02:40:00+08:00",
  "remark": "会员确认收货"
}
```

- 请求体可以不传，后端会按当前时刻记账。
- 行为规则：
  - 只允许 `sceneType=MALL`
  - 当前订单需要已经进入履约链，允许状态包括 `FULFILLING/WAIT_USE/FULFILLED/USED/PART_USED`
  - 成功后统一推进到：
    - `orderStatus=COMPLETED`
    - `fulfillmentStatus=FULFILLED`
    - `reviewStatus=PENDING_REVIEW`

- 成功响应：

```json
{
  "code": "SUCCESS",
  "message": "success",
  "data": {
    "orderNo": "MAL202606220001",
    "orderStatus": "COMPLETED",
    "fulfillmentStatus": "FULFILLED",
    "reviewStatus": "PENDING_REVIEW",
    "updatedAt": "2026-06-22T02:40:00+08:00"
  }
}
```

### 新增订单状态轻量快照接口

- 新增：
  - `GET /api/bff/orders/{orderNo}/status-snapshot`
- 鉴权要求：
  - 只要求登录态
  - `GET` 不要求签名
- 返回字段：

```json
{
  "code": "SUCCESS",
  "message": "success",
  "data": {
    "orderNo": "MAL202606220001",
    "sceneType": "MALL",
    "orderStatus": "FULFILLING",
    "paymentStatus": "paid",
    "fulfillmentStatus": "PROCESSING",
    "refundStatus": "NONE",
    "aftersaleStatus": "PROCESSING",
    "logisticsStatus": "DELIVERING",
    "reviewStatus": "NONE",
    "payNo": "PAY202606220001",
    "version": 1782100860000,
    "updatedAt": "2026-06-22T02:32:00+08:00",
    "ticketVoucherVersion": 0,
    "ticketVouchersSummary": []
  }
}
```

- 口径说明：
  - `version` 取当前订单主状态和辅助状态里最新一条 `updatedAt` 的毫秒时间戳
  - `ticketVoucherVersion` 只在票务订单有意义；商城/酒店返回 `0`
  - `ticketVouchersSummary` 只返回票务订单的轻量票码摘要，不回完整码图

## 前端影响

- 物流页或订单详情页如果保留“确认收货”按钮，必须改调：
  - `POST /api/bff/orders/{orderNo}/confirm-receive`
- 不允许再做本地“确认收货成功”假状态。
- 订单详情静默轮询改调：
  - `GET /api/bff/orders/{orderNo}/status-snapshot`
- 前端应按 `version` 或 `updatedAt` 判断是否需要重刷完整详情，不要再本地拼装支付、履约、售后、物流、评价状态。

## 兼容性

- 这两个接口都是新增接口，不改已有 Path。
- `confirm-receive` 虽然是 `POST`，但和图片上传一样，属于登录态免签名白名单。
- 非商城订单调用 `confirm-receive` 时会返回稳定业务错误，前端不要把票务/酒店订单接进该入口。

## 本地验证

- `~/.local/bin/mvn -q -pl hellokitty-park-bff-service,hellokitty-park-order-service,hellokitty-park-common -am -DskipTests compile`
- `~/.local/bin/mvn -q -pl hellokitty-park-bff-service,hellokitty-park-order-service,hellokitty-park-common -am -Dtest=BffOrderControllerTest,UnifiedOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`

## UAT 验证建议

- 登录态调：
  - `POST /api/bff/orders/{orderNo}/confirm-receive`
  - `GET /api/bff/orders/{orderNo}/status-snapshot`
- 核对：
  - 商城订单确认收货后，列表/详情状态推进到 `COMPLETED/FULFILLED`
  - `reviewStatus` 变成 `PENDING_REVIEW`
  - 状态快照返回 `paymentStatus/fulfillmentStatus/refundStatus/aftersaleStatus/logisticsStatus/reviewStatus`
  - 票务订单快照能返回 `ticketVoucherVersion/ticketVouchersSummary`
