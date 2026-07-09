# 小程序票务订单核销状态轮询比对

日期：2026-06-17

## 前端提交

- hkp-mp `95b1a78 补齐票务订单核销状态刷新`
- hkp-admin `81e2c2f 补齐票种智游宝商品编码配置`

## 比对结论

- hkp-mp 新增订单详情页 15 秒轮询逻辑，仍调用既有 `GET /api/bff/orders/{orderNo}`，没有新增后端接口路径。
- hkp-admin 新增票种 `zhiyoubaoGoodsCode` 表单字段，后端已在 `TicketProductView.SkuRule`、保存仓储和订单商品属性映射中支持。
- order-service 已有智游宝订单状态回调处理：按 `orderCode/subOrderCode/ticketCode` 匹配 `park_order_fulfillment`，写入 `usedNum/totalNum/ticketStatus`，并推进订单状态到 `WAIT_USE/PART_USED/USED/FULFILLED`。
- BFF 订单详情直接透出 order-service 的 `ticketVouchers[]`，字段包含 `ticketStatus/usedNum/totalNum/codeImage/qrImage/qrCodeUrl`，可支撑小程序停留券码页时轮询刷新。

## 验证

- 已重新拉取前端接口仓库：`hkp-mp` 当前分支快进到 `95b1a78`；`hkp-admin` 当前分支为 `81e2c2f`。
- 后端代码比对确认 `BffOrderController.detail -> OrderClient.detail -> UnifiedOrderService.detail` 走实时订单详情。
- 后端代码比对确认 `UnifiedOrderService.handleZhiyoubaoOrderStatusCallback` 会更新履约凭证和订单状态，`ticketVouchers()` 会返回更新后的 `ticketStatus/usedNum/totalNum`。
- UAT 已发布 order；真实核销刷新需在配置真实智游宝 `goodsCode` 并成功出票后，用智游宝回调或闸机核销事件做端到端复测。
