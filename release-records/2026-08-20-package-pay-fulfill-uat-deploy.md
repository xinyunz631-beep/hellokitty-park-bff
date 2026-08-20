# 套餐支付履约修复 UAT 发布

- 日期：2026-08-20
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，HEAD `04141801`
- Jenkins：[hellokitty-park-uat-deploy #51](https://hellokitty-uat.yoursite.xin/jenkins/job/hellokitty-park-uat-deploy/51/) `SUCCESS`，约 67s
- 勾选模块：仅 `DEPLOY_ORDER`
- 前序同主题构建：[#46](https://hellokitty-uat.yoursite.xin/jenkins/job/hellokitty-park-uat-deploy/46/)～[#50](https://hellokitty-uat.yoursite.xin/jenkins/job/hellokitty-park-uat-deploy/50/) 已发布 ORDER / PROMOTION 幂等确认、子单 `WAIT_USE`、发券失败不阻断、去掉缺失唯一约束

## 本次变更

- 套餐智游宝出票失败不再整单自动退款；拆单发券后主单落到 `WAIT_USE`。
- 已支付消息只重试履约，不再重复写 `PAYMENT_PAID`。
- 跨业态套餐向智游宝补传出行人 `credentials`。

## 卡单说明

- 原卡单 `TKT20260819171440561S7222V` 在补发支付消息后已拆出 7 个子项并完成发券，随后因智游宝 `商品编码不存在` 被旧逻辑整单退款 1 分，主单现为 `REFUNDED`。
- 该单微信侧已退成功，不能再改回已支付。前端请用新套餐单验证。

## 验证证据

- 本地：`UnifiedOrderServiceTest` 套餐出票失败不退款、套餐 credentials、已支付幂等相关用例通过。
- Jenkins #51：`GIT_BRANCH=uat`，仅 ORDER。
- 未操作 `prod` 分支，未触发生产 Jenkins。
