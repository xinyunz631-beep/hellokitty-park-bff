# 商城深大上报补齐净运费

## 变更说明

商城未满 200 元收 10 元运费时，本地 `payableAmountCent`（PayInfo 收款）含运费，但深大 `GoodsInfo` 此前只含商品行，导致深大「收款金额」与「实际收入」差运费，月初无法结转。

## 行为

- 净运费 = `freightAmountCent - freightDiscountCent`（满 200 包邮抵扣后为 0，不上报运费）
- 默认：净运费并入 `GoodsInfo` 最后一行 `PaySum`
- 可选配置 `ORDER_SHENDA_FREIGHT_GOODS_CODE` / `hellokitty.order.shenda.freight-goods-code`：净运费单独成行（需深大已建对应商品编码）

## 影响

- 模块：`order`
- 正向单、退款深大单据共用 `shendaGoodsInfo`

## 验证

- 单测：`handlePaymentPaidShouldIncludeNetFreightInShendaGoodsPaySum`
- 单测：`handlePaymentPaidShouldUploadFreightAsSeparateShendaGoodsWhenConfigured`
- 历史测试单若黄工已在深大删除，无需回补；发布后新单即可对齐

## 测试注意

未满 200 元测试单会含 10 元运费；核对深大时应用「商品实付 + 净运费」对比微信实付，勿只看商品标价。
