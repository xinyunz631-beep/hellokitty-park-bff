# 白名单兑换券小票合计回原价（餐饮/旅拍）

## 背景

2026-09-01 全量回填 itemAmount 导致旧 POS 0 元兑换卡死（见 2026-09-01-pos-gift-receipt-total.md
回滚说明）。业务仍要求大额兑换券（餐饮家庭套餐 390、亲子旅拍 298）小票合计展示原价；
新人礼小礼物等小额礼品券维持 0 元收款口径不变。

## 方案

新增配置 `hellokitty.thirdparty.pos-mobile-api.receipt-original-amount-coupon-templates`
（默认写死两个模板，Nacos 可覆盖，置空即全部恢复 0 元口径）：

- `HKP-PKG-1088-DINING-CASTLE` 城堡餐厅家庭套餐兑换券
- `HKP-PKG-1088-PHOTO-FAMILY` 298 元亲子旅拍兑换券

白名单内礼品券在现金应付 amount=0 时，试算/确认对外把 productList.itemAmount 回填为
目录原价×数量；落库快照仍为 0。白名单外礼品券（新人礼小礼物等）不受影响，保持 itemAmount=0。

## 风险与验证要求

旧 POS 付款页按 itemAmount 收款：餐饮/旅拍兑换时 POS 将显示应收=原价，需门店实测
能否以支付码/兑换方式结账。**若无法结账，把该配置置空（或移除对应模板）并重发
thirdparty 即可整体恢复 0 元口径**，无需改代码。

## 验证

- `PosMobileApiServiceTest#tryCalcOrderShouldOverlayWhitelistedPhotoGiftCatalogPriceOnReceiptTotal`
  （旅拍回 298、amount=0）
- 既有用例锁定新人礼模板 itemAmount=0.00 不受白名单影响
- Tests run: 40, Failures: 0
