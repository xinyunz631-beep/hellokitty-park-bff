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

## UAT 验证建议

- 登录态调用：
  - `GET /api/bff/orders?sceneType=ALL`
  - `GET /api/bff/orders/{orderNo}`
- 核对：
  - 列表和详情都返回 `payNo/paymentStatus/selectedCouponNos/paidAt/payExpireAt`
  - 未支付订单 `paymentStatus=unpaid` 且有 `payExpireAt`
  - 已支付订单 `paymentStatus=paid` 且有 `paidAt/payNo`
  - 退款中/已退款订单分别回显 `refunding/refunded`
