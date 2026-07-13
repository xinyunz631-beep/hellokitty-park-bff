# POS 退单会员权益负数量兼容修复

- 日期：2026-07-13
- 分支：`uat -> prod`
- 影响模块：`hellokitty-park-thirdparty-service`
- 影响接口：`POST /mobileapi/control/tryCalcOrder`、`POST /control/mobileapi/tryCalcOrder`

## 问题

旧 POS 在退单界面查询会员权益时仍调用 `tryCalcOrder`，并使用负数量表达退货商品，例如：

```text
10701049157,-1,79.00
```

兼容服务原先把该请求按正常下单解析，要求数量必须大于 `0`，因此返回 `productInfo 数量格式错误`，POS 无法继续展示退单会员权益。

## 修复

- `tryCalcOrder` 识别旧 POS 的负数量商品行，并按绝对数量调用 promotion 试算。
- 兼容响应中的商品数量和金额沿用正向会员权益试算口径，避免把负数量传入 promotion-service。
- `confirmOrder` 和普通下单解析仍要求数量大于 `0`，不放宽正式下单校验。

## 验证

- `productInfo=10701049157,-1,79.00` 在 `tryCalcOrder` 中按数量 `1` 试算。
- 回归验证返回 `productAmount=79.00`、`favorable=1.58`、`amount=77.42`。
- 回归验证普通下单解析负数量时仍返回 `productInfo 数量格式错误`。

## 发布提示

- 需要发布：`hellokitty-park-thirdparty-service`
- 本次只提交并推送代码，不触发 Jenkins 发布。
