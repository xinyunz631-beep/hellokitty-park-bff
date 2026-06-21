# 小程序订单中心全量清单和状态计数

## 背景

小程序订单中心当前只能按单个业态调用 `GET /api/bff/orders?sceneType=TICKET/MALL/HOTEL`，前端需要自行并发聚合三类订单并本地计算 Tab 计数。为避免“全量清单”和“状态计数”继续被误判为缺口，BFF 补齐聚合接口，同时保留既有单业态列表兼容。

## 后端变更

- `GET /api/bff/orders` 保持原响应 `List<BffOrderView>`，新增支持 `sceneType=ALL`，按 `TICKET/MALL/HOTEL` 聚合并按 `createdAt` 倒序返回。
- 新增 `GET /api/bff/orders/page`，默认 `sceneType=ALL`，支持 `status` 和 `page/current/size/pageSize`，响应包含 `list/items/total/page/current/size/pageSize/statusCounts/tabCounts/sceneCounts/tabs`。
- 新增 `GET /api/bff/orders/status-counts`，默认 `sceneType=ALL`，轻量返回 `total/statusCounts/tabCounts/sceneCounts/tabs`。
- 聚合接口复用下游 `order-service` 既有 `list` 查询，因此仍沿用 30 分钟超时未支付过滤：`PENDING_PAYMENT/PAYING` 且创建超过 30 分钟的订单不会进入列表或计数。

## 前端影响

- 旧代码可继续使用 `GET /api/bff/orders?sceneType=TICKET/MALL/HOTEL`。
- 订单中心可直接改用 `GET /api/bff/orders/page?sceneType=ALL&page=1&pageSize=20` 做全量列表。
- Tab 数量可读 `tabCounts` 或 `tabs[]`；若只需要数量，可调用 `GET /api/bff/orders/status-counts?sceneType=ALL`。
- `status` 支持 `all/pendingPay/pendingReceive/pendingReview/aftersale`，也支持直接传原始订单状态如 `PENDING_PAYMENT`。

## 鉴权和签名

- 新增和增强接口均为登录态 `GET`，需要 `Authorization: Bearer <accessToken>`，不需要 HMAC 签名。

## 验证

- 本地编译通过：`~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-bff-service -am compile`。
- UAT 发布验证待本次提交后回填。
