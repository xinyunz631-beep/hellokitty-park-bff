# 亲子旅拍兑换券移出小票回原价白名单

日期：2026-09-05

## 背景

2026-09-02 白名单（`receipt-original-amount-coupon-templates`）把 `HKP-PKG-1088-PHOTO-FAMILY`
和 `HKP-PKG-1088-DINING-CASTLE` 一起列入，命中后 `productList.itemAmount` 回填目录原价。

生产复现（2026-09-05 13:54–13:56，门店 001028，商品 11406073736 儿童驾照套餐二，会员 LEGACY_10225）：

- 试算带券 `6260904761221543` 返回 `amount=0.00`，但 `itemAmount=298.00`；
- 零售 POS（天使乐园零售POS V4.0.15）付款页按 `itemAmount` 收现金，屏幕显示应收 298、优惠 0，
  收银员两次试算后无法确认，没有 confirmOrder；
- 对照 2026-09-01 15:22 同门店同商品同券模板成功核销（WXS_DN0005_20260901152115_1）：`itemAmount=0.00`。
- 9-2 白名单上线后旅拍券零核销。

餐饮不受影响：餐饮 POS 用"现金抵扣券"支付方式按行金额结账（2026-09-05 CYPOS-…8300/8301 销售、退货均正常）。

## 变更

- 白名单默认值只保留 `HKP-PKG-1088-DINING-CASTLE`；旅拍恢复 `itemAmount=0` 的 0 元收/退款口径。
- 销售试算、退货试算（负数量）、确认返回三处共用同一白名单，一并生效。
- 生产 Nacos 未配置该键，运行时用代码默认值，无需改 Nacos；`docs/nacos` 模板同步。

## 前端影响

- 旅拍兑换：POS 行金额/合计回到 0，实收 0；明细行 `price` 仍为 298。
- 旅拍退货：POS 应退现金 0；券按既有链路退回会员。
- 餐饮无变化。

## 验证

- `PosMobileApiServiceTest#tryCalcOrderShouldKeepPhotoGiftItemAmountZeroForRetailPosCheckout`
- `PosMobileApiServiceTest#tryCalcOrderShouldKeepPhotoGiftReturnItemAmountZeroForRetailPosRefund`
- 既有 `tryCalcOrderShouldPrintDiningGiftCatalogPriceOnReceiptTotal` 锁定餐饮仍回 390
- Tests run: 45, Failures: 0
