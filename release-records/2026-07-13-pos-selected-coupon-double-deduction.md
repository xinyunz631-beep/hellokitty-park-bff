# POS 已选券重复抵扣修复

- 日期：2026-07-13
- 分支：`uat -> prod`
- 影响模块：`hellokitty-park-thirdparty-service`
- 影响接口：`POST /mobileapi/control/tryCalcOrder`（含 `/control/mobileapi/tryCalcOrder`）

## 生产证据

2026-07-13 12:13 的商城 POS 试算快照 `7260713743980458`：

- 商品原价：`159.00`
- 会员折扣：`3.18`
- 优惠券抵扣：`5.00`
- 总优惠：`8.18`
- 正确应付：`150.82`

促销服务计算正确，但 POS 付款页在商品折后金额 `150.82` 之外又显示“线上优惠 `5.00`”，
最终把付款金额错误计算为 `145.00`。

## 根因

thirdparty-service 在旧 mobileapi 的 `productPromoCode/productPromoCodeList` 中额外返回了：

```text
value=5.00
price=5.00
```

券优惠已经包含在 `favorable=8.18`、`amount=150.82` 和商品分摊金额中，
POS 又把 `price=5.00` 识别为“线上优惠”支付项，造成同一张券重复抵扣。

旧深大 mobileapi 的真实历史协议中，券码对象 `value=0` 且不存在 `price` 字段；
实际优惠只通过 `usePromoList/favorable/amount` 表达。

## 修复

- `productPromoCodeList` 和 `productPromoCode` 保留券号、模板和名称，供 POS 选券及确认订单使用。
- 券码对象统一恢复旧协议：`productPromoRuleId=00001`、`promoCodeType=2`、`value=0.00`，不再返回 `price` 字段。
- 实际优惠继续由 `usePromoList`、`favorable`、`amount` 和商品分摊金额表达，只计算一次。
- 历史订单退款快照中的已选券也移除 `price` 并归零 `value`，避免退款再次出现线上优惠抵扣。

## 验证

- 付款页试算：`productAmount=159.00`、`favorable=8.18`、`amount=150.82`。
- 商品行：`price=159.00`、`itemAmount=150.82`。
- 已选券：券号保留、`value=0.00`、无 `price` 字段。
- 历史退款：退款金额仍为 `150.82`，已选券不再作为第二笔支付优惠。

## 发布提示

- 需要发布：`hellokitty-park-thirdparty-service`
- 本次只提交并推送代码，不触发 Jenkins 发布。
