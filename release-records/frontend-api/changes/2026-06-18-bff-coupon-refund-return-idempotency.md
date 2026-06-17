# 小程序退券返还幂等补齐

## 背景

- `hkp-mp` 退款返还请求会传 `idempotencyKey`，但 promotion-service 之前只记录日志。
- 首次请求会把 `USED` 券返还为 `AVAILABLE/EXPIRED`；同一请求重复提交时，由于券已不再是 `USED`，响应可能变成 `returnedCount=0`，不利于前端重试和支付/售后闭环。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `POST /api/bff/promotion/coupons/refund-return` | `idempotencyKey` 从透传字段升级为真实幂等键；同一当前用户、同一 `idempotencyKey`、同一 `orderNo/refundNo/couponNos` 重复提交时返回首次响应 |

## 规则

- 幂等维度是 `userId + idempotencyKey`，当前用户仍由 BFF token 注入，前端不能传用户身份字段。
- 如果同一幂等键被不同 `orderNo/refundNo/couponNos` 复用，返回 `PROMOTION_REFUND_RETURN_IDEMPOTENCY_CONFLICT`。
- 如果同一幂等键的首次请求仍在处理中，返回 `PROMOTION_REFUND_RETURN_PROCESSING`，前端可稍后重试。
- 不传 `idempotencyKey` 时保持原行为：只返还当前仍处于 `USED` 的券。

## 前端动作

- 退款、售后或重试场景继续稳定传同一个 `idempotencyKey`。
- 不要用同一个 `idempotencyKey` 提交不同订单、不同退款单或不同券号集合。

## 发布/验证

- 本地 `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-promotion-service -am compile` 通过。
- 待提交并发布 `promotion` 到 UAT 后回填 commit、迁移和接口验证结果。
