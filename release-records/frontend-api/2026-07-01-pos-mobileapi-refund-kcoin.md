# POS mobileapi 退券与 K 币展示修复

- 日期：2026-07-01
- 分支：uat -> prod
- 影响模块：thirdparty-service、admin-config-service

## 变更

- `confirmReturnGoods` 消费促销退券返回结果，并向 POS 响应透传 `coupon`、`returnedCouponNos`、`pendingReviewCouponCount`、`notReturnedCouponCount`、`couponReturnStatus`。
- `tryCalcOrder` 查询会员 K 币余额，回填 `availCardCoin`、`canUseKCoin`，并支持 `cardCoin` / `actCoin` 入参参与本次应付金额计算。
- 退货试算按订单原始 K 币/活动币使用比例回填 `cardCoin` / `actCoin` 退款金额。
- 本地 POS 模拟器增加 `cardCoin`、`actCoin` 输入，便于验证卡币/K币储值支付字段。
- 新增 `V77` 将 K币兑换商品专属券退券策略调整为 `PARTIAL_RETURN`，避免商品级兑换券在部分退货时被标记为不返还。

## 发布提示

- 需要发布：`hellokitty-park-thirdparty-service`、`hellokitty-park-admin-config-service`。
- 本窗口只提交并推送代码，不触发 Jenkins 发布。
