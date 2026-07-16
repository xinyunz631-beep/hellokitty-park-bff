# POS 退单优惠券价值金额修复

## 现象

金额券正单已显示 `value=5.00`，但复用原订单快照试算退单时，
POS 的“选择会员可用优惠信息”仍显示“价值金额 `0.00`”。

## 根因

退单快照转换只对 `productPromoCode` 的 `value/amount` 恢复负券额，
`productPromoCodeList` 仍被统一归零，导致 POS 选券窗口无法取得退券金额。

## 修复

- 带 `_couponPaymentAllocations` 的新订单快照，从原已选券 `amount` 恢复退单券额。
- 新快照 `productPromoCodeList.value=-5.00`、`productPromoCode.value/amount=-5.00`。
- 未命中原订单、重新试算的退单候选券 `value` 同样按负数返回。
- POS 退单按 `-155.82 - (-5.00)=-150.82` 计算，避免正 `value=5.00` 被再次相减并向下取整成 `-160.00`。
- 商品结算基数保持 `-155.82`，现金退款保持 `-150.82`。
- 无券支付标记的历史 `145.00` 快照和归零券字段快照继续返回 `value=0.00`，避免改变历史实收退款。

## 发布提示

- 需要发布：`hellokitty-park-thirdparty-service`
- 本次仅提交并推送代码，不触发 Jenkins。
