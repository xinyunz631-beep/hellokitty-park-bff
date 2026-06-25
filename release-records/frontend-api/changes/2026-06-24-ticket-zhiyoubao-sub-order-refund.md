# 小程序智游宝单张票退票子票号修复

- 日期：2026-06-24
- 影响端：小程序、hkp-mp
- 类型：行为修复、无新增路径、无字段变化

## 背景

UAT 订单 `TKT20260624162913331B2A2F` 支付出票成功后，用户从订单详情发起退款，前端收到：

```text
失败: 非法的请求订单号不存在
```

排查三方日志确认：

- 智游宝出票父单号为 `TKT20260624162913331B2A2F`。
- 智游宝子票号为 `TKT20260624162913331B2A2F-1`。
- 智游宝订单查询返回 `scenicThirdCode=TKT20260624162913331B2A2F-1`、`returnNum=0`。
- 旧退票 XML 误传父单号 `TKT20260624162913331B2A2F`，智游宝返回 `非法的请求订单号不存在`。

## 变更

- 智游宝票务退票取号顺序调整为优先子票号：
  - `scenicThirdCode`
  - `subOrderCode/subOrderNo`
  - `ticketCode/voucherCode/couponCode`
  - 本地履约 `voucherCode/lineNo/vendorOrderNo`
  - 最后才兜底 `orderCode/orderNo`
- 修复单张票场景中 `fields.orderCode` 为父单时覆盖子票号的问题。
- 前端请求方式和响应字段不变。

## 前端影响

- 前端不需要改请求参数。
- 继续调用 `POST /api/bff/orders/{orderNo}/refunds` 即可。
- 退款失败 toast 不再因为后端误传父单号而显示 `非法的请求订单号不存在`。

## 验证

- UAT 失败订单定位：`TKT20260624162913331B2A2F`。
- UAT 三方日志确认旧请求传父单号，智游宝返回 `code=6/非法的请求订单号不存在`。
- 本地新增 `UnifiedOrderServiceTest.refundShouldPreferZhiyoubaoSubOrderCodeWhenPayloadOrderCodeIsParent`。
- 本地验证：`git diff --check` 通过。
- 本地验证：`~/.local/bin/mvn -q -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过。
- 已提交并发布 UAT：`de9b8db fix(order): 修复智游宝退票子票号取值`，order 服务 health 返回 `UP`，公网 BFF health 返回 `200 UP`，`traceId=codex-health-after-zhiyoubao-suborder-refund-de9b8db`。
- UAT 问题订单 `TKT20260624162913331B2A2F` 修复后退款成功，订单/履约/退款状态均为 `REFUNDED`。
- 退款单：`RF202606241650203E05DE8F`，支付退款单：`PFR2026062416502172d675017bcc`，微信渠道退款号：`50303507512026062458088575919`，渠道状态：`PROCESSING`。
- 智游宝三方日志：`id=200 QUERY_ORDER_REQ code=0 成功`，`id=201 RETURN_TICKET_NUM_NEW_REQ business_order_no=TKT20260624162913331B2A2F-1 code=0 成功`，`traceId=codex-refund-zhiyoubao-suborder-20260624`。
