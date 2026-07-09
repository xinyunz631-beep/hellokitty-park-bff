# 2026-06-25 小程序票务每日售卖窗口过滤

## 背景

小程序门票预定页在 `16:00` 后仍能看到并点击年卡商品，但进入确认单时后端返回“当前不在每日售卖时间段内：00:00-16:00”。该错误说明下单校验正确，问题在票务只读接口仍把不在每日售卖窗口内的商品返回成可展示、可选状态。

## 接口变化

- `GET /api/bff/tickets/products`
  - 当前时间不在商品 `dailySaleStartTime/dailySaleEndTime` 每日售卖窗口内时，该商品不再返回。
- `GET /api/bff/tickets/products/{productCode}`
  - 当前时间不在每日售卖窗口内时返回 `BFF_TICKET_PRODUCT_DAILY_SALE_CLOSED`。
- `GET /api/bff/tickets/products/{productCode}/calendar`
  - 当前时间不在每日售卖窗口内时返回空分页。
- `POST /api/bff/tickets/products/calendar-batch`
  - 当前时间不在每日售卖窗口内时，对应商品返回 `status=NOT_SALEABLE`、`days=[]`，`message` 返回每日售卖时间段。

## 前端影响

- 门票预定页不应再展示当前不可售窗口内的商品为可点击购买态。
- 若页面存在旧缓存或已发出的 `calendar-batch` 请求，应按 `NOT_SALEABLE` 和空 `days` 移除或禁用商品卡片。
- 价格库存仍以日历和确认单为准；每日售卖窗口以服务端当前时间判断。

## 后续纠偏

- 2026-06-25 已通过 [小程序票务每日售卖窗口按游玩日收口](2026-06-25-bff-ticket-daily-sale-window-visit-date-scope.md) 修正过滤范围：
  - 商品列表和详情无 `visitDate`，不再按每日售卖窗口过滤。
  - 日历、报价、确认单和下单只在 `visitDate=服务端当天` 时校验每日售卖窗口。
  - 明天及后续游玩日不受当前时间段影响。

## 验证

- 本地 `InternalMiniProgramTicketControllerTest` 覆盖：
  - `16:01` 时 `00:00-16:00` 商品不再出现在商品列表。
  - 商品详情返回 `BFF_TICKET_PRODUCT_DAILY_SALE_CLOSED`。
  - 批量日历返回 `NOT_SALEABLE` 和空 `days`。
- 已提交 `3a9d0a6` 并合并到 `prod@2a96d89`。
- 待发布 `admin-config,bff` 后补充 UAT 接口验证。
