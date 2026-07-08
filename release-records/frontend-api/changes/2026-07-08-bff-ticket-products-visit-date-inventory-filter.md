# 小程序门票商品按选中游玩日库存过滤

## 背景

小程序购票页调用 `GET /api/bff/tickets/products?visitDate=2026-07-08` 时，BFF 已经把 `visitDate` 传给 order-service，但 order-service 商品列表 SQL 只按商品发布状态、渠道和商品大类筛选，没有按选中游玩日的每日库存行筛选。

生产只读核对发现，2026-07-08 DMS 返回的是当日票：当日成人票 290、当日儿童票 180、当日优待票 180、夜公园票 180；新系统生产库中当日票 `10033/10034/10035` 在 2026-07-08 的库存行仍是 `restricted/暂无可售日期`，价格仍为 230/140/140。因此接口会漏出普通票/暑期票，且数据侧当日票价格也未同步到 DMS 口径。

## 变更

- order-service 小程序票务商品列表把 `visitDate` 从 controller 传到 repository 和 MyBatis。
- `admin_ticket_product` 列表增加选中游玩日过滤：
  - 商品游玩日期范围覆盖 `visitDate`。
  - `blackout_dates` 不包含 `visitDate`。
  - 存在 `admin_ticket_inventory_day.inventory_date = visitDate` 的每日库存行。
  - 每日库存行必须 `publish_status = 'published'`、`sale_status = 'onSale'`。
  - 每日库存剩余量必须大于 0。
- 原有当前时间售卖周期、当日每日售卖时间窗过滤保留。

## 前端影响

- 路径、入参、响应字段不变。
- 前端继续传 `visitDate` 即可。
- 商品列表会按选中游玩日期过滤，不再展示该日期没有可售库存行的商品。
- 如果生产库存/价格同步仍未修复，2026-07-08 当日票会因为库存行为 `restricted` 被后端过滤掉；正确展示当日票和价格还需要补齐票务同步/配置数据。

## 发布验证

- 待发布模块：`hellokitty-park-order-service`。
- 发布后复验：
  - `GET /api/bff/tickets/products?size=100&visitDate=2026-07-08`
  - 返回商品只应来自 2026-07-08 当天 `admin_ticket_inventory_day` 已发布、onSale、剩余量大于 0 的库存行。
  - 当日票 `10033/10034/10035` 需要先修正库存/价格同步后才会出现在 2026-07-08 列表。
- 本地验证：
  - `TicketRuntimeMapperXmlTest`
  - `mvn -pl hellokitty-park-order-service -am -Dtest=OrderLifecycleMapperXmlTest,TicketRuntimeMapperXmlTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -pl hellokitty-park-order-service,hellokitty-park-bff-service -am -DskipTests compile`
