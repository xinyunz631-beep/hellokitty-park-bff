# 小程序订单列表按用户支持 1 年分页查询

- 日期：2026-06-26
- 影响端：小程序、hkp-mp
- 影响接口：`GET /api/bff/orders`、`GET /api/bff/orders/page`、`GET /api/bff/orders/status-counts`
- 类型：行为修复 / query 参数新增 / 默认过滤收口

## 背景

小程序订单列表和订单中心分页是按当前登录用户查询，不是后台跨用户订单中心。按 1000 万全局订单量评估时，该接口可以支持当前用户最近 1 年订单，但不能让 BFF 先把用户全量历史订单全部拉回再本地分页。

## 行为变更

- BFF 订单列表、分页列表、状态计数均按当前 token 用户查询，不接收 `userId/memberNo/openId/externalUserId`。
- `startAt/endAt` 为可选 query 参数，格式 `yyyy-MM-dd HH:mm`，也兼容 ISO offset 时间。
- 不传 `startAt/endAt` 时默认最近 1 年。
- 只传 `startAt` 或只传 `endAt` 时自动补齐 1 年窗口。
- 任意请求最大时间跨度 1 年。
- 超过 1 年返回 `ORDER_TIME_RANGE_TOO_LARGE`。
- `endAt` 仍按分钟包含处理，order-service 仓储层转为 `< endAt + 1 minute`。
- order-service `park_order` 查询在 count 和 list 两条 SQL 上同时增加 `created_at >= startAt`、`created_at < endExclusive`，继续使用 `(user_id, scene_type, created_at DESC, id DESC)` 索引。

## 前端影响

- 现有调用不传时间参数即可看到最近 1 年订单。
- 需要自定义历史范围时传 `startAt/endAt`，跨度不要超过 1 年。
- 页面分页仍走 `/api/bff/orders/page` 的 `page/current` 和 `size/pageSize`。
- 前端不要传用户标识；用户身份只从登录 token 取。

## 鉴权和签名

- 这三个接口仍为登录态 GET：`Authorization: Bearer <accessToken>`。
- GET 不要求请求签名。

## 验证

- 本地 `BffOrderControllerTest` 通过。
- 本地 `BffOrderAftersaleServiceTest` 通过。
- 本地 `UnifiedOrderServiceTest#list*` 通过。
- 本地 `OrderLifecycleMapperXmlTest` 通过。
- 本地 `bff,order -am compile` 通过。
- 待发布 `bff,order` 后补生产验证。
