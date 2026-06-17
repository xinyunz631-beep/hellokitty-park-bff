# 管理端会员卡累计统计停止返回假 0

## 背景

- 前端会员卡资产展示 `rechargeAmountTotalCent/rechargeTimesTotal/consumptionAmountTotalCent/consumptionTimesTotal`。
- 后端当前没有真实累计充值/消费统计源，接口记录要求无真实来源时返回 `null`，但 `member-card` 详情映射仍写死为 `0`。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `GET /api/admin-config/members/profiles/{memberNo}/member-card` | 无真实累计充值/消费统计源时，四个累计字段返回 `null`，不再返回假 0 |

## 规则

- 当前不伪造累计充值/消费次数和金额。
- 后续接入真实储值流水、交易流水或资产账本后，再改为真实聚合值。
- 余额、积分、成长值和卡状态字段不变。

## 发布/验证

- 待提交并发布 `admin-config` 到 UAT 后回填验证结果。
