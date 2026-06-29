# 订单支付只发成长值不发 K 币

## 背景

当前业务规则：商城、酒店、门票订单按实付金额发成长值，`1 元 = 1 成长值`；下单不赠送积分/K 币。

生产只读核对发现当前启用成长值方案 `points_linked=true`，且历史真实下单成长值记录里 `points_value` 非 0，现有运行逻辑会同步增加 K 币余额，不符合本规则。

## 后端变更

| 范围 | 变更 |
| --- | --- |
| member-service | `MemberGrowthService#postPaymentGrowth` 保留成长值计算：`payableAmountCent / 100 * growthValue`，当前默认即 `1 元 = 1 成长值` |
| member-service | 订单支付入账的 `pointsValue` 固定为 `0`，不再根据成长值方案的 `points_linked/points_multiplier` 同步发 K 币 |
| member-service | 退款扣减逻辑保持按原支付成长值记录反向扣减；历史订单如果曾经入账 points，退款仍会按历史记录扣减对应 points |

## 前端影响

- 小程序成长值页仍展示订单支付成长值增加。
- K 币余额和 K 币流水不会因为新下单增加。
- 历史订单退款若存在历史 points 入账，仍可能出现 K 币扣减流水，这是对旧数据的反向冲销。

## 验证

- 生产只读 SQL：当前启用方案 `growth_mall_mock/growth_ticket_paid_mock/growth_default_trade` 的 `points_linked=true`；真实 `hotelOrder/mallOrder/ticketOrder` 支付成长值记录均存在非 0 `points_value`。
- TDD RED：`MemberGrowthServiceTest#postPaymentGrowthShouldCreateGrowthRecordWithoutKcoinPoints` 在修复前失败，`pointsValue` 返回 60。
- GREEN：`~/.local/bin/mvn -pl hellokitty-park-member-service -am -Dtest=MemberGrowthServiceTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过。

## 待发布模块

- `member`

本次只提交并推送 `uat`、合并推送 `prod`，不执行 Jenkins 发布。
