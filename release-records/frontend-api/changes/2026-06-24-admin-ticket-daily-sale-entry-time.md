# 管理端票务每日售卖和入园时间字段补齐

## 变更摘要

- 后端管理平台票务商品补齐 `dailySaleStartTime`、`dailySaleEndTime`、`entryTimeText` 三个前端字段。
- `TicketProductUpsertRequest` 支持新增/编辑保存每日售卖起止时间和入园时间文案；`TicketProductView`、小程序 `BffTicketProductView` 列表和详情会原样返回。
- 新增 `admin_ticket_product.daily_sale_start_time`、`daily_sale_end_time`、`entry_time_text` 持久化字段，默认值分别为 `00:00`、`16:00`、`10:00-16:00`。
- BFF 票务报价、统一订单确认和统一订单创建会校验当前时间是否在后台配置的每日售卖时间内。

## 前端影响

- hkp-admin 可直接提交并回显 `dailySaleStartTime`、`dailySaleEndTime`、`entryTimeText`，不再只停留在前端表单态。
- 小程序票务列表/详情可读取 `dailySaleStartTime`、`dailySaleEndTime`、`entryTimeText`；`entryTimeText` 可用于详情页入园时间展示。
- 当当前时间不在每日售卖时间内，`POST /api/bff/tickets/quote` 返回 `BFF_TICKET_DAILY_SALE_TIME_CLOSED`，`POST /api/bff/orders/confirm` 和 `POST /api/bff/orders` 返回 `ORDER_TICKET_DAILY_SALE_TIME_CLOSED`。

## 验证

- 待本地编译测试、提交、UAT 发布后回填。
