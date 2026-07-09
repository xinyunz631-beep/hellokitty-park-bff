# 小程序门票预定批量库存日历接口

## 基本信息

- 日期：2026-06-21
- 分支：uat
- 提交：`26fbc2b`
- 发布环境：UAT 已发布
- 影响端：小程序
- 变更类型：新增 / 鉴权变更 / 行为变更

## 变更摘要

新增 `POST /api/bff/tickets/products/calendar-batch`，让门票预定页一次读取多个商品的日期库存摘要，不再按商品逐个调用旧 `/calendar`。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/bff/tickets/products/calendar-batch` | 不存在，门票预定页只能走 `GET /api/bff/tickets/products` + `N * GET /api/bff/tickets/products/{productCode}/calendar` | 新增批量日历摘要接口，返回多个商品的日期级 `minPriceCent/availableStock/saleStatus/restrictionReason` | 门票预定页切换为首屏 `products + calendar-batch` 两个核心请求，不再按商品循环调用旧 `/calendar` |
| POST | `/api/admin-config/mini-program/tickets/products/calendar-batch` | 不存在 | 新增 BFF 内部批量库存日历接口 | 前端无感知；仅作为 BFF 内部聚合来源 |

## 请求变化

- 新增字段：
  - `channel`：当前渠道，默认可传 `MINI_PROGRAM`
  - `productCodes[]`：本次需要聚合的票务商品编码
  - `startDate/endDate`：日期范围
  - `visitDate`：当前选中日期
- 删除字段：无
- 必填变化：
  - `productCodes[]`、`startDate`、`endDate` 不能为空
  - 单次最多 20 个商品
  - 日期范围最多 62 天
- Header/鉴权变化：
  - BFF 路径需要 `Authorization: Bearer <accessToken>`
  - 该接口虽然是 `POST`，但按只读批量查询处理，不要求 `X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature`

## 响应变化

- 新增字段：
  - `traceId`
  - `calendars[].productCode`
  - `calendars[].status`
  - `calendars[].message`
  - `calendars[].days[].date`
  - `calendars[].days[].minPriceCent`
  - `calendars[].days[].availableStock`
  - `calendars[].days[].saleStatus`
  - `calendars[].days[].restrictionReason`
- 删除字段：无
- 业务码/错误码：
  - `BFF_TICKET_CALENDAR_BATCH_PRODUCT_REQUIRED`
  - `BFF_TICKET_DATE_RANGE_INVALID`
  - `BFF_TICKET_CALENDAR_BATCH_UNAVAILABLE`
- 数据行为：
  - 同一商品未发布、不可见或暂无可售票种时，不让整批失败；该商品返回 `status=NOT_SALEABLE`
  - 日期维度按商品聚合多个 SKU：有可售库存返回 `ON_SALE`，库存为 0 返回 `SOLD_OUT`，其余不可售返回 `NOT_SALEABLE`

## 前端改造

- 是否需要改造：需要
- 改造点：
  - 门票预定页把跨商品库存摘要切到 `POST /api/bff/tickets/products/calendar-batch`
  - 保留旧 `GET /api/bff/tickets/products/{productCode}/calendar` 作为单商品详情或旧版兼容，不再在新版门票预定首屏循环调用
- 兼容策略：
  - 后端保留旧单商品 `calendar`
  - 前端切换前仍可继续使用旧链路

## 验证记录

- 环境：本地
- 请求：
  - `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service -am -DskipTests compile`
  - `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service -am -Dsurefire.failIfNoSpecifiedTests=false -Dtest=TicketAdminRepositoryTest,BffTicketControllerTest test`
- 结果：
  - compile 通过
  - `TicketAdminRepositoryTest` 通过，覆盖批量聚合和“不是循环旧单商品查询”
  - `BffTicketControllerTest` 通过，覆盖请求规范化和日期范围校验
- 环境：UAT
- 请求：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health`
  - 匿名 `POST https://hellokitty-uat.yoursite.xin/api/bff/tickets/products/calendar-batch`
  - `GET https://hellokitty-uat.yoursite.xin/api/admin-config/status`
- 结果：
  - 服务器侧 Jenkins job shell fallback 已发布 `admin-config`、`bff`
  - `/bff/actuator/health` 返回 `200 UP`，`traceId=873e7973068544b9a177f9cf273146d0`
  - 匿名 `POST /api/bff/tickets/products/calendar-batch` 返回 `401 AUTH_TOKEN_MISSING`，`traceId=d4cea9324e024c1aa9c503744e8e3f6f`，证明新路由已上线且鉴权链路正确
  - `/api/admin-config/status` 返回 `200 success=true`，`traceId=9b87753bba4248cd9462d2c54f85ef29`
