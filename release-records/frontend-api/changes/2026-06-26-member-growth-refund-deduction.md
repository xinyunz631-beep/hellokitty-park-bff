# 会员成长值退款扣减闭环

## 背景

会员成长值支付入账已通过 `order.payment.paid` 消息写入 `admin_member_growth_record`，但订单退款成功后没有对应的 `decrease` 流水，导致已退款订单仍保留成长值和 K 币。

## 变更

- 订单服务在退款成功后发布 `order.refund.succeeded` 事件，覆盖用户主动退款、系统退款、退款处理中补查成功和出票失败自动退款成功场景。
- 会员服务新增退款成功监听，按原 `GROWTH_PAY_{orderNo}` 入账流水和退款金额计算扣减，写入 `GROWTH_REFUND_{refundNo}`。
- 扣减流水 `changeType=decrease`，`growthValue/pointsValue` 为负数；整单退款扣完剩余成长值和 K 币，部分退款按金额比例扣减并按 `refundNo` 幂等。
- 会员服务补偿任务同时扫描漏消费支付单和漏扣减成功退款单，避免 MQ 短暂失败后长期不一致。

## 前端影响

- 管理端会员详情 `growthRecords[]/pointsRecords[]` 会出现退款扣减流水，前端按已有 `changeType=decrease` 和负数值展示即可。
- 小程序 `/api/bff/crm/growth`、`/api/bff/crm/growth/records`、`/api/bff/member/kcoin/balance`、`/api/bff/member/kcoin/ledgers` 读取的是扣减后的净值和流水。
- 无新增 HTTP 路径，无鉴权变化。

## 验证

- 本地 `MemberGrowthServiceTest` 覆盖退款成功写 `decrease` 流水、扣减 profile、重复退款消息不二次扣。
- 本地 `UnifiedOrderServiceTest#refundShouldTreatZhiyoubaoAlreadyReturnedAsSuccess` 覆盖退款成功后发布 `order.refund.succeeded`。
- 本地 `member,order -am compile` 通过。
