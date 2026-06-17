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

- 本地 `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- 已提交并推送 `fa9d59f fix(admin-config): 会员卡累计缺失返回空` 到 `uat`。
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config` 到 UAT；该 fallback 执行 Jenkins 维护的部署脚本，但不生成普通 Jenkins Web 构建号。
- UAT `hellokitty-admin-config` supervisor 状态 `RUNNING`，本机健康检查 `http://127.0.0.1:8086/actuator/health` 返回 `{"status":"UP"}`。
- UAT 外网受保护路由 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/members/profiles/MEMBER_TEST/member-card` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，traceId=`a237a3f337764745b01b6625b3f5056a`，管理端鉴权边界未放开。
