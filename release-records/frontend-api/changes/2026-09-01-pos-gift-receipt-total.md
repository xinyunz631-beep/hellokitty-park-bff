# 礼品兑换小票合计回原价

日期：2026-09-01

## 背景

城堡餐厅兑换券与新人礼-小礼物一样，现金应付是 0。旧 POS 小票合计读 `productList.itemAmount`，礼品券把该字段写成 0 后，小票合计/优惠都打成 0。

## 变更

- 试算和确认给 POS 的 `itemAmount` 回目录原价（餐饮 390）。
- `amount` 仍是 0，不收现金。
- 落库快照仍是 0，退货不弹出应退现金。

## 前端影响

- 无新字段。POS 小票合计应为商品原价，实收仍 0。

## 验证

- `PosMobileApiServiceTest#tryCalcOrderShouldPrintDiningGiftCatalogPriceOnReceiptTotal`
- `PosMobileApiServiceTest#tryCalcOrderShouldFullyRedeemPosZeroValueGiftCoupon`

## 2026-09-02 回滚说明

该修复上线（2026-09-01 16:12）后 POS 礼品券兑换全部卡死：旧 POS 付款页按
`productList.itemAmount` 收款，回填原价后 POS 视为应收现金（或校验金额不一致），
确认单无法发起（2026-09-02 三家门店试算成功但零确认，8-30 前每日多笔核销）。
`favorable` 补优惠同样不可行：2026-07-14 事故已证明旧 POS 会重复扣减 favorable。

结论：旧 POS 协议下"收款 0 元"要求 itemAmount=0 且 favorable=0，小票合计
（读 itemAmount）必然为 0，"合计显示原价"与"0 元收款"不可兼得。回滚回填逻辑，
小票合计恢复兑换券既有口径（合计 0，明细行 price 仍为原价）；对账口径不受影响
（深大账单按目录价上传，见 2026-09-01-dining-gift-catalog-price.md）。
