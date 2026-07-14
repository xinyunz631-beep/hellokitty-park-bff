# POS 付款实付金额兼容

- 日期：2026-07-14
- 影响模块：`hellokitty-park-thirdparty-service`
- 影响接口：`POST /mobileapi/control/tryCalcOrder`

## 生产实机结论

旧 POS 对同一响应存在两套读取行为：

- 付款页直接以 `productList.itemAmount` 作为收款金额；
- 小票合计会在 `productList.itemAmount` 基础上再次应用 `usePromoList`。

因此：

- 商品行返回原价时，付款页按原价收款；
- 商品行返回实付、同时返回 `usePromoList` 时，小票会重复扣优惠。

## 最终兼容

- `productList.itemAmount` 返回后台计算后的实付分摊金额；
- `amount` 返回最终现金应付金额；
- `favorable` 保留总优惠金额；
- 面向 POS 的销售试算将 `usePromoList` 返回空数组，避免小票重复扣减；
- `productPromoCode` 继续保留所选券号，但 `value=0` 且不返回 `price`，避免作为第二笔线上优惠；
- 确认订单内部快照仍保留优惠明细，供退款审计使用。

以 L1 餐饮 68 元商品叠加 5 元券为例：

```text
productAmount=68.00
favorable=8.40
amount=59.60
productList[0].itemAmount=59.60
usePromoList=[]
```

## 发布提示

- 仅需发布：`hellokitty-park-thirdparty-service`
- 本次不触发 Jenkins
