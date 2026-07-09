# 2026-06-25 小程序票务商品列表按 visitDate 收口售卖窗口

## 背景

小程序票务商品列表在服务端当天每日售卖窗口外仍会返回年卡等商品，用户进入确认单后才看到“当前不在每日售卖时间段内”。同时，明天及后续游玩日不能被今天的售卖截止时间误过滤。

## 接口变化

- `GET /api/bff/tickets/products`
  - 新增可选 query `visitDate`，格式 `yyyy-MM-dd`。
  - `visitDate` 不传时按服务端当天处理。
  - 只有 `visitDate=服务端当天` 且当前时间不在商品 `dailySaleStartTime-dailySaleEndTime` 内时，该商品不再返回。
  - `visitDate` 为明天或后续日期时，不因当前每日售卖时间段过滤商品。
  - 商品 `saleStartAt/saleEndAt` 售卖期继续按服务端当前时间过滤。

## 前端影响

- 门票/年卡列表页如果展示指定游玩日，应把当前选择的 `visitDate` 传给 `/api/bff/tickets/products`。
- 如果不传 `visitDate`，后端按今天处理，16:00 后会过滤 `00:00-16:00` 的当天不可售商品。
- 未来日期仍以日历、报价、确认单和下单接口做库存与最终可售校验。

## 验证

- 本地 `InternalMiniProgramTicketControllerTest` 覆盖：
  - `16:01` 未传 `visitDate` 时过滤 `00:00-16:00` 年卡商品。
  - `visitDate=2026-06-27` 时保留同一个年卡商品。
- 已提交 `uat@c871347` 并合并到 `prod`；本轮复核 `origin/prod..origin/uat` 为空。
- 2026-06-25 定向复测通过：
  - `mvn -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service,hellokitty-park-order-service -am -Dtest=InternalMiniProgramTicketControllerTest,AdminConsoleSecurityPropertiesTest,TicketAdminMapperXmlTest,BffTicketControllerTest,BffOrderControllerTest,UnifiedOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`

待发布 `admin-config,bff` 后补充 UAT 运行态验证。
