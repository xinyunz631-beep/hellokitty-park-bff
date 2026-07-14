# POS 小票合计与整单退券修复

- 日期：2026-07-14
- 影响模块：`hellokitty-park-thirdparty-service`、`hellokitty-park-promotion-service`
- 生产证据：销售单 `CYPOS-2026071403395369`、退单 `CYPOS-2026071403395370`

## 问题

- POS 商品行已显示实付 `59.60`，但旧客户端又按公开 `favorable=8.40` 取整扣减，导致小票合计显示 `51.60`；
- 整单退货调用沿用普通退款原因，餐饮券模板的 `MANUAL_REVIEW` 策略使券停留在 `pendingReview`，没有恢复可用。

## 修复

- POS 公开销售试算继续返回实付商品行，同时将 `favorable` 和 `usePromoList` 清零，避免客户端重复应用后台优惠；
- 确认订单内部快照继续保留完整优惠金额和优惠明细，退款分摊与审计不受影响；
- POS 整单退货使用 `POS_FULL_RETURN`，强制恢复本单已核销券；
- POS 部分退货继续遵循券模板原有返还策略。

## 预期

以 68 元商品、初级会员餐饮 9.5 折、叠加 5 元券为例：

```text
productList[0].itemAmount=59.60
amount=59.60
favorable=0.00
usePromoList=[]
```

旧 POS 现金取整后，小票合计和实收均显示 `59`；整单退货后，已用餐饮券恢复为可用。

## 发布提示

- 发布：`hellokitty-park-thirdparty-service`
- 发布：`hellokitty-park-promotion-service`
- 本次不触发 Jenkins
