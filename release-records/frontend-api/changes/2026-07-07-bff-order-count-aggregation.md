# 小程序订单计数下沉 order-service 聚合

## 影响接口

- `GET /api/bff/orders/page`
- `GET /api/bff/orders/status-counts`

## 背景

订单中心分页和状态角标原先由 BFF 拉取当前用户时间窗内完整订单详情后在内存聚合。订单量增大时，`statusCounts/tabCounts/sceneCounts/tabs` 会放大 order-service 订单号查询、详情装配、商品图回填和 BFF 内存过滤成本。

## 后端调整

- order-service 新增内部接口 `GET /api/order/orders/aggregate-counts`，按 `userId/memberNo/phone/includeNonMemberOrders/sceneType/startAt/endAt` 在数据库侧直接聚合：
  - `total`
  - `statusCounts`
  - `tabCounts`
  - `sceneCounts`
  - `tabs`
- order-service 内部订单列表新增可选 `status` 过滤，支持 `all/pendingPay/pendingReceive/pendingReview/aftersale/订单状态`。
- BFF `/api/bff/orders/status-counts` 改为直接调用 order-service 聚合结果。
- BFF `/api/bff/orders/page` 改为：
  - 当前页列表按 `sceneType/status/startAt/endAt/page/pageSize` 从 order-service 分页读取；
  - 页面角标和业态计数从 order-service 聚合读取；
  - 不再为了计数拉取当前用户完整订单详情。

## 口径保持

- 前端请求参数和响应字段保持不变。
- `sceneType=ALL` 仍聚合 `TICKET/MALL/HOTEL`。
- 默认时间窗仍为最近 1 年，最大跨度 1 年。
- 超过 30 分钟的 `PENDING_PAYMENT/PAYING` 未支付订单仍不进入列表和计数。
- `tabCounts.aftersale` 仍包含 `REFUND_REQUESTED/REFUNDING/PART_REFUNDED/REFUNDED/AFTER_SALE/CANCELED/CANCELLED/CLOSED`。
- `pendingReview` 保持当前 BFF 口径：商城已完成订单只有存在未评价商品时才计入待评价。

## 前端影响

- 前端无需改入参或字段读取。
- 订单中心页可继续读取 `statusCounts/tabCounts/sceneCounts/tabs` 渲染角标。
- `/api/bff/orders/page` 的 `total` 仍表示当前 `status` 筛选后的分页总数；各 Tab 角标来自全量同口径聚合。

## 验证

- 本地通过：
  - `mvn -q -pl hellokitty-park-bff-service,hellokitty-park-order-service -am -Dtest=BffOrderControllerTest,UnifiedOrderServiceTest,OrderLifecycleMapperXmlTest -Dsurefire.failIfNoSpecifiedTests=false test`

## 发布

- 需要发布：`hellokitty-park-common`、`hellokitty-park-order-service`、`hellokitty-park-bff-service`
