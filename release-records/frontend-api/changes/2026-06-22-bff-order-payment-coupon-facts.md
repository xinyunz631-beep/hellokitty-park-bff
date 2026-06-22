# 小程序订单列表和详情补齐支付与实选券事实

日期：2026-06-22

## 影响范围

- 小程序 BFF：
  - `GET /api/bff/orders`
  - `GET /api/bff/orders/{orderNo}`
  - `GET /api/bff/orders/{orderNo}/detail`

## 变更内容

### 订单列表接口形态保持不变

- `GET /api/bff/orders` 仍然返回 `List<BffOrderView>`，不是分页结构。
- 订单中心全量分页继续走：
  - `GET /api/bff/orders/page`
- 当显式传 `sceneType=ALL` 时，BFF 会聚合：
  - `TICKET`
  - `MALL`
  - `HOTEL`
- 聚合结果继续按 `createdAt` 倒序返回。

### 订单列表和详情新增支付与实选券事实字段

- `GET /api/bff/orders`
- `GET /api/bff/orders/{orderNo}`
- `GET /api/bff/orders/{orderNo}/detail`

现在统一补齐以下字段：

- `payNo`
  - 预支付流水号；前端支付结果页、主动查单和问题排查可以直接引用
- `paymentStatus`
  - 订单支付事实态，只返回：
    - `unpaid`
    - `paid`
    - `refunding`
    - `refunded`
- `selectedCouponNos`
  - 下单时真实勾选的券号列表；为空时返回 `[]`
- `paidAt`
  - 实际支付完成时间；未支付时为 `null`
- `payExpireAt`
  - 当前统一按订单 `createdAt + 30 分钟` 回传支付过期时间；前端不用再自行推算

## 前端影响

- 订单列表页如果需要三业态聚合，继续显式调：
  - `GET /api/bff/orders?sceneType=ALL`
- 列表和详情现在都能直接读取 `paymentStatus`，不要再从 `orderStatus` 推断支付态。
- 倒计时、支付过期文案和支付结果页可以直接读取 `payExpireAt/paidAt/payNo`。
- 券事实展示可以直接读取 `selectedCouponNos`，不用再拼装本地下单草稿或促销快照残留信息。

## 鉴权和兼容性

- 以上接口仍为 `登录` 接口：
  - 必须带 `Authorization: Bearer <accessToken>`
- 仍然是 `GET`：
  - 不要求 `X-Timestamp/X-Nonce/X-Body-Sha256/X-Signature`
- Path、方法和外层统一响应结构不变：
  - 只是扩展订单事实字段

## 本地验证

- `~/.local/bin/mvn -q -pl hellokitty-park-bff-service,hellokitty-park-order-service,hellokitty-park-common -am -DskipTests compile`
- `~/.local/bin/mvn -q -pl hellokitty-park-bff-service,hellokitty-park-order-service,hellokitty-park-common -am -Dtest=BffOrderControllerTest -Dsurefire.failIfNoSpecifiedTests=false test`

## UAT 发布验证

- 2026-06-22 已通过服务器侧 Jenkins job shell fallback 以 `BUILD_NUMBER=codex-uat-20260622-1b48fb5-cb62172-838c141` 发布 `bff,order`。
- 外部匿名 `GET https://hellokitty-uat.yoursite.xin/api/bff/orders?sceneType=ALL&page=1&size=10` 返回 `401 AUTH_TOKEN_MISSING`，`X-Trace-Id=8d65d3d8ed5d4f3cabebbf669fe528f9`，说明 BFF 外层路由与鉴权链路已恢复。
- 用户在浏览器 Preview 看到的登录态 `success=false, code=INTERNAL_ERROR, message="/api/order/orders failed"` 首轮已在 UAT 机内复现：`GET http://127.0.0.1:8081/api/order/orders?userId=SMOKE&sceneType=TICKET&page=1&size=5` 返回 `500 INTERNAL_ERROR`，`X-Trace-Id=4d87dd4ba2c240c581000ea44445d5ca`。
- 2026-06-22 已将修复提交 `a639475f8c2b3a2745e131d9283ea6a09c0b797f` 通过服务器侧 Jenkins job shell fallback 以 `BUILD_NUMBER=codex-uat-20260622-a639475-order-fix` 二次发布 `order`。
- 二次发布后，UAT 机内 `GET http://127.0.0.1:8081/api/order/orders?userId=codex-uat-order-verify-a639475&sceneType=ALL&page=1&size=10` 返回 `200 success=true`，`X-Trace-Id=262bf3f4ca354fcba4b986131305335d`。
- 本窗口使用短 TTL 的临时 BFF access session 做登录态只读复验，外部 `GET https://hellokitty-uat.yoursite.xin/api/bff/orders?sceneType=ALL&page=1&size=10` 返回 `200 success=true`，`X-Trace-Id=9de8725c58e5496fb159005bfc7f399d`；`GET https://hellokitty-uat.yoursite.xin/api/bff/orders/status-counts?sceneType=ALL` 返回 `200 success=true`，`X-Trace-Id=715ecf8e031f4ba2a6d7efad5fb28cec`。
- 本次临时验证用户没有现成订单，因此响应 `data=[]`，只能确认登录态聚合查询已恢复；`payNo/paymentStatus/selectedCouponNos/paidAt/payExpireAt` 的非空业务样例仍需要用真实有单会员再补一轮回读。
- 2026-06-22 已将修复提交 `d873aabab32d6a823a655d01532e06fb656c93fe` 通过服务器侧 Jenkins job shell fallback 以 `BUILD_NUMBER=codex-uat-20260622-d873aab-order-fix` 再次发布 `order`。
- 发布前，UAT 机内使用真实有单用户 `ob7513fb5vN_2SF-bngc9tYyuG7Y` 调 `GET http://127.0.0.1:8081/api/order/orders?userId=ob7513fb5vN_2SF-bngc9tYyuG7Y&sceneType=ALL&page=1&size=10` 仍返回 `{"success":false,"code":"INTERNAL_ERROR","message":"/api/order/orders failed"}`。
- 本次发布后，同一真实有单用户在 UAT 机内回读 `GET http://127.0.0.1:8081/api/order/orders?userId=ob7513fb5vN_2SF-bngc9tYyuG7Y&sceneType=ALL&page=1&size=10` 返回 `200 success=true`，`X-Trace-Id=0c56e42ca804429e830355c4bbaa7f86`，并回读到非空 `data.list`。
- 本窗口复用该用户当前在线的 BFF 登录态，从公网调用 `GET https://hellokitty-uat.yoursite.xin/api/bff/orders?sceneType=ALL&page=1&size=10` 返回 `200 success=true`，`X-Trace-Id=08758a079abb42c2bd499afe5bceb664`；响应为真实非空列表，已观察到：
  - 酒店单含非空 `paidAt/payNo`
  - 商城单正常返回 `selectedCouponNos=[]`
  - 票务、商城、酒店三业态可同屏聚合返回
