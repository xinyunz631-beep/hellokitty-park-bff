# POS 选券价值金额修复

## 现象

深大 POS 的“选择会员可用优惠信息”窗口显示金额券“价值金额”为 `0.00`，
现场无法使用满 150 减 5 元券完成抵扣。

## 根因

上一版只在已选券中返回 `productPromoCode.amount=5.00`，候选券和已选券的
`value` 仍为 `0.00`。现场 POS 选券窗口读取的是 `value`，因此无法取得抵扣金额。

## 修复

- 未选金额券：`productPromoCodeList.value` 返回券面抵扣额。
- 已选金额券：`productPromoCodeList/productPromoCode.value` 返回实际抵扣额，
  `productPromoCode.amount` 同步保留。
- 159 元示例保持商品券前结算基数 `155.82`、券抵扣 `5.00`、现金 `150.82`。
- 继续不返回 `price`，避免 POS 在现金净额上重复扣券。
- 新协议退单的 `value/amount` 同步返回负数；旧 `145.00`、归零券字段的历史快照保持兼容。

## 发布提示

- 需要发布：`hellokitty-park-thirdparty-service`
- 本次仅提交并推送代码，不触发 Jenkins。
