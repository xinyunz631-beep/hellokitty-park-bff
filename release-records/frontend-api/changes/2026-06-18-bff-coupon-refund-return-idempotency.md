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
- 已提交并推送 `63e88b5 fix(promotion): 补齐退券返还幂等` 到 `uat`。
- 已通过服务器侧 Jenkins job shell fallback 发布 `promotion` 到 UAT；该 fallback 执行 Jenkins 维护的部署脚本，但不生成普通 Jenkins Web 构建号。
- UAT 当前没有 `flyway_schema_history`，promotion 服务启动不会自动应用 Flyway 历史；已按同一迁移脚本 `V7__add_coupon_refund_return_idempotency.sql` 在 UAT PostgreSQL 容器执行幂等建表。
- UAT 数据库已存在表 `promotion_refund_return_operation`，唯一约束 `uk_promotion_refund_return_idempotency` 已存在。
- UAT `hellokitty-promotion` supervisor 状态 `RUNNING`，本机健康检查 `http://127.0.0.1:8082/actuator/health` 返回 `{"status":"UP"}`。
- UAT 外网受保护路由 `POST https://hellokitty-uat.yoursite.xin/api/bff/promotion/coupons/refund-return` 返回 `401 AUTH_TOKEN_MISSING`，traceId=`766fd6d901624df48d8c67d7cfb28d7f`，登录边界未放开。
