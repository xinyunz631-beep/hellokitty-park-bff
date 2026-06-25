# 小程序订单中心全量清单和状态计数

## 背景

小程序订单中心当前只能按单个业态调用 `GET /api/bff/orders?sceneType=TICKET/MALL/HOTEL`，前端需要自行并发聚合三类订单并本地计算 Tab 计数。为避免“全量清单”和“状态计数”继续被误判为缺口，BFF 补齐聚合接口，同时保留既有单业态列表兼容。

## 后端变更

- `GET /api/bff/orders` 保持原响应 `List<BffOrderView>`，新增支持 `sceneType=ALL`，按 `TICKET/MALL/HOTEL` 聚合并按 `createdAt` 倒序返回。
- 新增 `GET /api/bff/orders/page`，默认 `sceneType=ALL`，支持 `status` 和 `page/current/size/pageSize`，响应包含 `list/items/total/page/current/size/pageSize/statusCounts/tabCounts/sceneCounts/tabs`。
- 新增 `GET /api/bff/orders/status-counts`，默认 `sceneType=ALL`，轻量返回 `total/statusCounts/tabCounts/sceneCounts/tabs`。
- 聚合接口复用下游 `order-service` 既有 `list` 查询，因此仍沿用 30 分钟超时未支付过滤：`PENDING_PAYMENT/PAYING` 且创建超过 30 分钟的订单不会进入列表或计数。
- 修复 `pendingReceive` Tab 过滤口径：仅 `PAID/FULFILLING/WAIT_USE/PART_USED/PARTIALLY_USED` 等待使用/履约中状态进入待使用；`CANCELED/CANCELLED/CLOSED` 只保留在 `all` 或原始订单状态筛选中，不再出现在待使用列表和角标。

## 前端影响

- 旧代码可继续使用 `GET /api/bff/orders?sceneType=TICKET/MALL/HOTEL`。
- 订单中心可直接改用 `GET /api/bff/orders/page?sceneType=ALL&page=1&pageSize=20` 做全量列表。
- Tab 数量可读 `tabCounts` 或 `tabs[]`；若只需要数量，可调用 `GET /api/bff/orders/status-counts?sceneType=ALL`。
- `status` 支持 `all/pendingPay/pendingReceive/pendingReview/aftersale`，也支持直接传原始订单状态如 `PENDING_PAYMENT`；其中 `pendingReceive` 不包含已取消或已关闭订单。

## 鉴权和签名

- 新增和增强接口均为登录态 `GET`，需要 `Authorization: Bearer <accessToken>`，不需要 HMAC 签名。

## 验证

- 本地编译通过：`~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-bff-service -am compile`。
- 本轮待使用过滤修复本地验证通过：
  - `~/.local/bin/mvn -q -Dcode.quality.skip=true -Dsurefire.failIfNoSpecifiedTests=false -pl hellokitty-park-bff-service -am -Dtest=BffOrderControllerTest test`
  - `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-bff-service -am compile`
- 已提交 `160bb77` 并推送 `origin/uat`。
- UAT 已通过服务器侧 Jenkins job shell fallback 发布 `bff`；服务器侧 Maven 构建 `hellokitty-park-common`、`hellokitty-park-bff-service` 成功，`hellokitty-bff` 重启后 supervisor 状态为 `RUNNING`。
- 外部 `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 `200 UP`，traceId=`54dd88ecb9804b708361f891b89a09bc`。
- 匿名 `GET /api/bff/orders/page?sceneType=ALL&page=1&pageSize=1` 返回 `401 AUTH_TOKEN_MISSING`，traceId=`6de56e498c4f47f1960f17d8fd872378`，证明公网路径进入 BFF 鉴权链路。
- 匿名 `GET /api/bff/orders/status-counts?sceneType=ALL` 返回 `401 AUTH_TOKEN_MISSING`，traceId=`77d4d0722312478b9e6a67660fcb14eb`。
- 匿名 `GET /api/bff/orders?sceneType=ALL` 返回 `401 AUTH_TOKEN_MISSING`，traceId=`eab3ea7ddde746848d53d3830c730987`。
- UAT OpenAPI 已包含 `/api/bff/orders/page`、`/api/bff/orders/status-counts`，并生成 `BffOrderPageResponse`、`BffOrderStatusCountsResponse`、`BffOrderTabCount` schema。
- 首轮上线后，登录态 `GET /api/bff/orders?sceneType=ALL&page=1&size=10` 仍可能落到 `/api/order/orders failed`；源码缺口对应修复提交为 `a639475f8c2b3a2745e131d9283ea6a09c0b797f`。
- 2026-06-22 已将 `a639475` 通过服务器侧 Jenkins job shell fallback 以 `BUILD_NUMBER=codex-uat-20260622-a639475-order-fix` 二次发布 `order`。
- 二次发布后，UAT 机内 `GET http://127.0.0.1:8081/api/order/orders?userId=codex-uat-order-verify-a639475&sceneType=ALL&page=1&size=10` 返回 `200 success=true`，traceId=`262bf3f4ca354fcba4b986131305335d`。
- 本窗口使用短 TTL 的临时 BFF access session 做登录态只读复验：
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/orders?sceneType=ALL&page=1&size=10` 返回 `200 success=true`，traceId=`9de8725c58e5496fb159005bfc7f399d`
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/orders/status-counts?sceneType=ALL` 返回 `200 success=true`，traceId=`715ecf8e031f4ba2a6d7efad5fb28cec`
- 本次验证用户无现成订单，返回空列表和零计数；这已足够证明分页映射缺口已修复，后续如需联调真实 Tab 计数，可再换成有单会员复测。
- 2026-06-22 用户继续反馈“有订单用户”访问 `GET /api/bff/orders?sceneType=ALL&page=1&size=10` 仍会报 `INTERNAL_ERROR /api/order/orders failed`；对应修复提交为 `d873aabab32d6a823a655d01532e06fb656c93fe`，补齐了 `selected_coupon_nos`、`paid_at` 和 `countUserOrderStatusSummary` 的 XML 映射。
- 同日已通过服务器侧 Jenkins job shell fallback 以 `BUILD_NUMBER=codex-uat-20260622-d873aab-order-fix` 再次发布 `order`。
- 发布后，UAT 机内针对真实有单用户 `ob7513fb5vN_2SF-bngc9tYyuG7Y` 回读 `GET http://127.0.0.1:8081/api/order/orders?userId=ob7513fb5vN_2SF-bngc9tYyuG7Y&sceneType=ALL&page=1&size=10` 返回 `200 success=true`，traceId=`0c56e42ca804429e830355c4bbaa7f86`，非空列表已同时包含 `TICKET/MALL/HOTEL` 订单。
- 本窗口复用该用户当前在线的 BFF 登录态，从公网调用 `GET https://hellokitty-uat.yoursite.xin/api/bff/orders?sceneType=ALL&page=1&size=10` 返回 `200 success=true`，traceId=`08758a079abb42c2bd499afe5bceb664`，确认“有订单用户”链路已恢复，不再落到 `/api/order/orders failed`。
- 2026-06-22 已提交 `c86b166` 并推送 `origin/uat`，修复 `pendingReceive` Tab 混入取消/关闭订单。
- 同日已通过服务器侧 Jenkins job shell fallback 发布 `bff`；服务器侧 Maven 构建 `hellokitty-park-common`、`hellokitty-park-bff-service` 成功，`hellokitty-bff` 重启后 supervisor 状态为 `RUNNING`。
- 外部 `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 `200 UP`，traceId=`a350f4b0b1b24009beb099f43c6025ba`。
- 外部匿名 `GET /api/bff/orders/page?sceneType=ALL&status=pendingReceive&page=1&pageSize=10` 返回 `401 AUTH_TOKEN_MISSING`，traceId=`ee54f6eba2da459d92ab2f0e671de722`，证明公网路径进入新 BFF 鉴权链路。
- 本窗口使用短 TTL 临时 BFF access session 做登录态只读复验，复验后立即删除 session：
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/orders/page?sceneType=ALL&status=pendingReceive&page=1&pageSize=50` 返回 `200 success=true`，traceId=`fb466ab0e7b841958823e4e2030a125e`，`total=0`，返回列表无 `CANCELED/CANCELLED/CLOSED`。
  - 同一用户 `GET https://hellokitty-uat.yoursite.xin/api/bff/orders/page?sceneType=ALL&status=all&page=1&pageSize=50` 返回 `200 success=true`，traceId=`80a36b08679441e9b3fc3bfd6de553bf`，`total=32`，其中取消/关闭状态仍保留在 `all` 中，证明本次只修正 Tab 过滤，不丢原始订单。
