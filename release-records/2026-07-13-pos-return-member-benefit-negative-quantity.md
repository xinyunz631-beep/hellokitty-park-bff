# POS 退单会员权益负数量兼容修复

- 日期：2026-07-13
- 分支：`uat -> prod`
- 影响模块：`hellokitty-park-thirdparty-service`
- 影响接口：`POST /mobileapi/control/tryCalcOrder`、`POST /mobileapi/control/confirmOrder`（含 `/control/mobileapi/*` 兼容路径）

## 问题

旧 POS 在退单时不调用 `tryCalcReturnGoods/confirmReturnGoods`，而是继续调用
`tryCalcOrder/confirmOrder`，并使用负数量表达退货商品，例如：

```text
10701049157,-1,79.00
```

生产实测退款流水为：

- 原单：`WXS_DN0001_20260713102823_1`
- 退款单：`WXS_DN0001_20260713102823_2`
- 退款商品：`10701049157,-1,79.00`

`tryCalcOrder` 兼容后已经能返回负应收，但 `confirmOrder` 仍把负数量当正常销售单解析，
连续返回 `POS_PRODUCT_INFO_INVALID / productInfo 数量格式错误`。

## 修复

- `tryCalcOrder` 识别旧 POS 的负数量商品行，并按绝对数量调用 promotion 试算。
- 返回 POS 的数量、商品金额、优惠金额和应收金额保留负号，避免 POS 把退款当作正向收款。
- `confirmOrder` 识别全负数量退款单，按 `_N -> _1` 规则关联旧 POS 原单，并复用现有退货退券链路。
- 负数量退款的第三列按旧 POS 单价字段处理；正常 `confirmOrder` 仍要求正数量，不放宽销售单校验。
- 同一退款流水按 `退款 billNum + 原单号 + productInfo` 幂等，避免 POS 重试导致重复退券。

## 验证

- `productInfo=10701049157,-1,79.00` 在 promotion 中按数量 `1` 试算。
- `tryCalcOrder` 返回 `productAmount=-79.00`、`favorable=-1.58`、`amount=-77.42`。
- `confirmOrder` 的 `_2` 退款流水关联 `_1` 原单，退款金额 `77.42`，整单退款并调用退券接口。
- 模板为人工审核退回策略时，兼容响应返回 `couponReturnStatus=pendingReview`。
- 回归验证正常正数量 `confirmOrder` 下单、K 币扣款和餐饮券上报逻辑不变。

## 发布提示

- 需要发布：`hellokitty-park-thirdparty-service`
- 本次只提交并推送代码，不触发 Jenkins 发布。
