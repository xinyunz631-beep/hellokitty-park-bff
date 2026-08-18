# 结算可用折扣券按折扣率打几折

## 背景

- 管理端折扣券模板已保存 `couponType=PERCENT`、`discountPercent=50`（5 折），会员券资产接口也能读到这两个字段。
- 小程序结算页读取的是 `GET /api/bff/promotion/coupons/available` 和 `POST /api/bff/promotion/quote` 的 `availableCoupons[]`。
- 该视图此前只有 `discountAmountCent`，折扣券面额为 0，前端把没有金额也没有折扣率的券过滤成「暂无可用优惠券」；试算也把 0 元面额当成 0 元立减，选中后不打 5 折。

## 变更概览

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/promotion/coupons/available` | `availableCoupons[]` 只有立减金额，折扣券金额为 0 | 补齐 `discountPercent/maxDiscountCent` | 已有 `hkp-mp` 会用 `discountPercent` 展示 5 折，无需改包 |
| POST | `/api/bff/promotion/quote` | 选中折扣券按 `discountAmountCent=0` 立减 | 按折扣率对匹配商品行试算，`discountPercent=50` 即打 5 折 | 继续传 `selectedCouponNos`；应付金额以 quote 结果为准 |
| POST | `/api/bff/orders/confirm` | 同上，确认单不打折 | 走同一 quote 链路，确认单按 5 折应付 | 无需改入参 |

## 字段约定

- `discountPercent=50` 或 `5` 都表示 5 折（实付 50%）。
- `maxDiscountCent` 有值时封顶。
- 目标范围为 `ITEM/SKU` 时，只对匹配行打折，不误伤购物车其它商品。
- `discountAmountCent` 仍是模板面额，折扣券通常为 0；页面展示优先读 `discountPercent`。

## 前端影响

- `hkp-mp` 结算页已有 `formatDiscountPercent(coupon.discountPercent)`；本轮不改小程序代码。
- 发布 promotion 后，工作日购买适用商品（例如成人票 `10940`）应能看到 5 折券，选中后应付打对折。

## 验证

- 定向测试：`percentCouponShouldDiscountMatchingTicketByHalf`、`percentCouponShouldCapDiscountByMaxAmount`、`availablePercentCouponShouldExposeDiscountPercent`
