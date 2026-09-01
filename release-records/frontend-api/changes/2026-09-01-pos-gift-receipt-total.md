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
