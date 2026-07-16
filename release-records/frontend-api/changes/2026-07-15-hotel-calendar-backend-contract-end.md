# 酒店日历由后台合同失效时间限制

- 日期：2026-07-15
- 影响端：小程序酒店首页、订单服务
- 变更类型：酒店可订窗口行为调整
- 接口：
  - `GET /api/bff/hotels`
  - `GET /api/bff/hotels/{hotelId}`

## 行为变化

- 小程序接口保持使用既有 `bookingWindowDays` 字段，不新增字段，不要求小程序改造。
- 订单服务按酒店资料 `expiredAt` 动态收窄 `bookingWindowDays`，防止静态天数每天向合同截止日之后漂移。
- 酒店资料超过 `expiredAt` 后，不再出现在小程序酒店列表。
- 日期计算固定使用 `Asia/Shanghai` 业务时区。

## 生产配置

- `CastleHotel.bookingWindowDays`：`90` 调整为 `47`。
- `CastleHotel.expiredAt`：调整为 `2026-08-31 23:59:59+08:00`。
- 2026-09-01 起的酒店房态已全部停售，实际可售记录为 `0`。

## 发布

- 后端模块：`hellokitty-park-order-service`
- 不需要数据库迁移。
- 小程序代码已撤回，不需要因本次限制重新上传小程序。

## 验证

- `HotelRuntimeMapperXmlTest` 通过。
- 生产配置计算结果：`runtimeDays=47`、`runtimeCalendarEnd=2026-08-31`。
- `git diff --check` 和 MyBatis XML 格式检查通过。
