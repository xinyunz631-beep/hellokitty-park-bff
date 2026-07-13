# POS 零元礼品券按商品原价上报深大

- 日期：2026-07-13
- 分支：`uat -> prod`
- 影响模块：`hellokitty-park-thirdparty-service`
- 影响接口：`POST /mobileapi/control/confirmOrder`（含 `/control/mobileapi/confirmOrder`）

## 生产证据

POS 订单 `WXS_DN0001_20260713102823_1` 使用券实例 `6260704000001973`：

- 券类型：`GIFT`
- 券模板：`5260701050000394`
- 券优惠金额：`discountAmountCent=0`
- 商品编码：`10701049157`
- 商品原金额：`7900` 分

原实现只处理餐饮场景且要求券优惠金额大于 `0`，因此零元 GIFT 礼品券核销后不会向深大上报。

## 修复

- 深大上报条件改为 POS 试算中已选择的 `GIFT` 兑换券，不再依赖券优惠金额。
- 商城和餐饮 POS 的 GIFT 兑换券统一进入深大上报流程。
- 深大商品编码取 POS 实际兑换商品编码。
- 深大 `sellprice`、商品 `PaySum` 和支付 `PaySum` 取该商品一件原单价；不再取券优惠金额。
- 有目标商品编码时优先匹配目标商品；订单级零元 GIFT 券目标为空时取 POS 第一条实际商品。
- 普通金额券、折扣券和会员折扣不触发该兑换券上报逻辑。

## 验证

- 零元 GIFT 券：`goodscode=10701049157`、`GoodsCount=1`、`sellprice=79.00`、`PaySum=79.00`。
- 既有餐饮 GIFT 券：继续按兑换商品一件原单价上报。
- POS 正常下单、负数量退款确认、K 币扣退款测试均通过。

## 发布提示

- 需要发布：`hellokitty-park-thirdparty-service`
- 本次只提交并推送代码，不触发 Jenkins 发布。
