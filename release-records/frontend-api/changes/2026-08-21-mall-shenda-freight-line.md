# 2026-08-21 商城深大运费单独一行并带快递费名称

## 背景

必辉同步明细把 10 元快递费并进商品金额，销售明细看不到「线上快递费」。例如 `MAL2026082114131047685222S` 实际上报 `GoodsInfo` 只有一行 `PaySum=109.00`（商品 99 + 运费 10）。

## 行为

- 净运费（`freightAmountCent - freightDiscountCent`）必须单独成行，不再并入商品 `PaySum`
- 运费行 `goodsname=线上快递费`，`goodscode` 默认 `HKP_MALL_FREIGHT`，可用 `ORDER_SHENDA_FREIGHT_GOODS_CODE` 覆盖
- 商品行补 `goodsname`，便于明细直接展示名称
- 满 200 包邮净运费为 0 时仍不上报运费行

## 影响

- 模块：`order`
- 正向单、退款深大单据共用 `shendaGoodsInfo`
- 已上报的历史单不会自动改；发布后新单按拆行同步

## 验证

- `handlePaymentPaidShouldIncludeNetFreightInShendaGoodsPaySum`
- `handlePaymentPaidShouldUploadFreightAsSeparateShendaGoodsWhenConfigured`
