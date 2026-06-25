# 2026-06-25 小程序票务旧下单入口复用统一校验

## 背景

`POST /api/bff/orders/confirm` 和 `POST /api/bff/orders` 已经按 `visitDate=服务端当天` 才校验每日售卖窗口，但旧兼容入口 `POST /api/bff/orders/submit` 仍由 BFF 自己促销试算、锁券后调用老 `order-service /orders` 落库，没有复用统一票务下单校验，容易和确认单、统一创建单口径不一致。

## 接口变化

- `POST /api/bff/orders/submit`
  - 票务场景 `sceneType=TICKET` 转入统一创建链路。
  - 后端按真实后台票务商品、SKU、库存、`visitDate`、每日售卖窗口和履约配置重新校验。
  - 每日售卖窗口只在 `visitDate=服务端当天` 时阻断；未来游玩日不因当前时间段被拦截。
  - 仍保留旧响应 `BffOrderSubmitResponse`，仍在 `createPayment != false` 且应付金额大于 0 时自动创建预支付。
- 商城、酒店旧 `orders/submit` 逻辑本次不改，避免扩大兼容影响。

## 前端影响

- 已经调用新 `POST /api/bff/orders` 的页面无变化。
- 仍调用旧 `POST /api/bff/orders/submit` 的票务页面，会获得和新统一下单一致的后端校验结果。
- 票务旧下单入参继续使用 `OrderSubmitRequest`；票种 ID 从 `items[].attributes.skuId` 或 `variantCode` 透传到统一创建链路，游玩日继续使用 `items[].attributes.visitDate` 或 `context.visitDate`。

## 验证

- 本地 `BffOrderControllerTest.submitTicketShouldUseUnifiedCreateForDailySaleValidation` 覆盖旧票务 submit 转入统一创建链路，且不再走 BFF 本地 `promotion.quote/lock` 和老 `orderClient.create`。
- 本地 `UnifiedOrderServiceTest.createShouldRejectTodayTicketVisitDateBeforePromotionLockAfterCurrentDailySaleWindow` 覆盖当天 `16:01` 后创建票务订单返回 `ORDER_TICKET_DAILY_SALE_TIME_CLOSED`，且不会促销锁券或落库。
- 本地 Maven：
  - `mvn -pl hellokitty-park-bff-service,hellokitty-park-order-service -am -Dtest=BffOrderControllerTest,UnifiedOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`
