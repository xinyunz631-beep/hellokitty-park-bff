# 2026-06-25 小程序票务每日售卖窗口按游玩日收口

## 背景

小程序门票预定页在 `16:00` 后选择未来游玩日时，仍被每日售卖窗口过滤成“暂无可预订门票”。每日售卖时间只应该限制当天购当天票的操作，不能影响明天及之后的游玩日展示、报价、确认单和下单。

## 接口变化

- `GET /api/bff/tickets/products`
  - 商品列表新增可选 query `visitDate`。
  - 未传 `visitDate` 时按服务端当天处理；如果当前不在 `dailySaleStartTime/dailySaleEndTime` 内，当天不可售商品不返回。
  - 前端切换到明天或后续日期时必须传对应 `visitDate`；未来游玩日不因当前时间段被过滤。
- `GET /api/bff/tickets/products/{productCode}`
  - 商品详情无 `visitDate`，不再按每日售卖时间返回 `BFF_TICKET_PRODUCT_DAILY_SALE_CLOSED`。
- `GET /api/bff/tickets/products/{productCode}/calendar`
  - 仅当日历行日期等于服务端当天，且当前时间不在 `dailySaleStartTime/dailySaleEndTime` 内时，过滤当天日历行。
  - 未来游玩日不受当前时间段影响。
- `POST /api/bff/tickets/products/calendar-batch`
  - 仅当 `days[].date` 等于服务端当天，且当前时间不在每日售卖窗口内时，返回当天不可售。
  - 未来游玩日保留原 `SUCCESS/days[]` 响应。
- `POST /api/bff/tickets/quote`
  - 仅当最终 `visitDate` 等于服务端当天时校验每日售卖窗口。
  - 未来游玩日不返回 `BFF_TICKET_DAILY_SALE_TIME_CLOSED`。
- `POST /api/bff/orders/confirm`、`POST /api/bff/orders`
  - 仅当票务 `visitDate` 等于服务端当天时校验每日售卖窗口。
  - 未来游玩日不返回 `ORDER_TICKET_DAILY_SALE_TIME_CLOSED`。
- `POST /api/bff/orders/submit`
  - 2026-06-25 追加修复：旧票务下单入口转入统一创建链路，复用同一套 `visitDate=服务端当天` 每日售卖窗口校验。
  - 未来游玩日不返回 `ORDER_TICKET_DAILY_SALE_TIME_CLOSED`。

## 前端影响

- 门票预定页切换到明天或后续日期时，后端不会因为当前时刻超过当天售卖截止时间而清空商品或日历。
- 只有选择服务端当天作为游玩日时，前端才需要按 `NOT_SALEABLE`、空当天日历或每日售卖窗口错误展示不可购状态。

## 验证

- 本地 `InternalMiniProgramTicketControllerTest` 覆盖：
  - 商品列表无 `visitDate` 时按服务端当天处理，`16:01` 后过滤 `00:00-16:00` 的当天不可售商品。
  - 商品列表传未来 `visitDate` 时保留同一个商品，不因当前时间段过滤。
  - 商品详情无 `visitDate` 时不按每日售卖窗口过滤。
  - `calendar` 和 `calendar-batch` 未来日期保留可售，当天日期在 `16:01` 后被过滤。
- 本地 `BffTicketControllerTest` 覆盖：
  - `quote` 未来日期在 `16:01` 后仍成功。
  - `quote` 当天日期在 `16:01` 后返回 `BFF_TICKET_DAILY_SALE_TIME_CLOSED`。
- 本地 `UnifiedOrderServiceTest` 覆盖：
  - 统一确认单未来日期在 `16:01` 后仍成功。
  - 统一确认单当天日期在 `16:01` 后返回 `ORDER_TICKET_DAILY_SALE_TIME_CLOSED`。
- 2026-06-25 追加 `BffOrderControllerTest` 和 `UnifiedOrderServiceTest` 覆盖：
  - 旧 `POST /api/bff/orders/submit` 票务场景转入统一创建链路，不再走 BFF 本地促销锁券和老订单落库。
  - `POST /api/bff/orders` 当天日期在 `16:01` 后返回 `ORDER_TICKET_DAILY_SALE_TIME_CLOSED`，且不会进入促销锁券和订单落库。
- 本地 Maven：
  - `mvn -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service,hellokitty-park-order-service -am -Dtest=InternalMiniProgramTicketControllerTest,BffTicketControllerTest,UnifiedOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -pl hellokitty-park-bff-service,hellokitty-park-order-service -am -Dtest=BffOrderControllerTest,UnifiedOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`
