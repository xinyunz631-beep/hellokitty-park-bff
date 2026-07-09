# 小程序统一订单空选券不再自动套券

## 背景

- 小程序酒店确认单 `POST /api/bff/orders/confirm` 在前端未选择优惠券时，`selectedCouponNos` 会传空或不传。
- 运行中的 promotion 试算把“空选券”错误解释成“自动把当前用户所有可用券都参与最优计算”，导致低价测试商品会被直接抵到 `0` 分。
- 酒店确认单前端对 `payableAmountCent <= 0` 有本地保护，最终展示“酒店确认单金额暂不可用，请稍后再试”。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `POST /api/bff/promotion/quote` | `selectedCouponNos` 为空数组或不传时，不再自动套用任意可用券，只返回可用券列表与无券试算结果 |
| `POST /api/bff/orders/confirm` | 统一确认单沿用同样的空选券语义；未显式选券时，`promotionQuote/payableAmountCent` 不再被后台自动券抵成 `0` |
| `POST /api/bff/orders/unified` | 创建订单沿用同样语义；只有前端显式传入 `selectedCouponNos` 时才锁券并抵扣 |

## 规则

- `selectedCouponNos` 是“用户主动选择的券号集合”，不是“允许后端自由自动匹配的候选范围”。
- `selectedCouponNos=[]` 与不传 `selectedCouponNos` 语义一致：本次只返回可用券列表，不自动套用任何券。
- 若前端显式传入券号，后端仍会校验这些券是否适用于当前订单；不适用继续返回 `PROMOTION_COUPON_NOT_AVAILABLE`。

## 前端动作

- 酒店、票务、商城确认单如果希望抵券，必须继续显式传入用户当前选中的 `selectedCouponNos`。
- 如果前端希望展示“最优优惠”，需要自己在拿到可用券列表后让用户确认选券，不能再依赖后端空参自动抵扣。

## 发布/验证

- 本地提交：`12b8d69 fix(promotion): 修复统一订单空选券自动套券`。
- 本地验证：
  - `git diff --check`
  - `~/.local/bin/mvn -q -pl hellokitty-park-promotion-service -am -Dtest=PromotionServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `~/.local/bin/mvn -q -pl hellokitty-park-promotion-service -am -DskipTests compile`
- 已通过服务器侧 Jenkins job shell fallback 发布 `promotion`，发布后 `hellokitty-promotion` 健康检查 `127.0.0.1:8082/actuator/health` 返回 `UP`。
- UAT 回查：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 `200 UP`，traceId=`c045d01287944cecb37810534f6c06bb`
  - 匿名 `POST https://hellokitty-uat.yoursite.xin/api/bff/orders/confirm` 返回 `401 AUTH_TOKEN_MISSING`，traceId=`d72f1cddd1214671ba7703b1a205d515`
  - UAT 机内重放酒店确认单：
    - `POST http://127.0.0.1:8081/api/order/orders/confirm?userId=ob7513fb5vN_2SF-bngc9tYyuG7Y`
    - 请求为 `HKP-HOTEL-001 / room_kitty_suite / rate_suite_ticket_bundle / 2026-06-22 -> 2026-06-23 / quantity=1`
    - 响应 `payableAmountCent=100`、`discountAmountCent=0`、`promotionQuote.appliedDiscounts=[]`
    - 同时仍返回 `availableCoupons`，但 `selected=false`，证明未显式选券时只展示可用券，不自动抵扣
