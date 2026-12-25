# 门票预订页动态售卖窗口与结算页带价日期反查接口

- 日期：2026-12-25（含增量修订）
- 对应前端契约：`hkp-admin@feature/admin-business-platform@b01d526` (`docs/codex/admin-api-requirements/mp-bff-requirements/ticket-booking-window-and-checkout-dates-2026-12-25.md`)
- 影响端：HelloKitty 小程序（`hkp-mp`）、BFF、Order
- 变更类型：新增只读接口 / 免签名白名单补充 / 180 天上限收口与当日 2 日票跨日配对修订（不改数据库表结构，不改 `admin-config-service`，不改任何既有接口）
- 待发布模块：`hellokitty-park-order-service` → `hellokitty-park-bff-service`（先发布 `order`，确认健康检查 `UP` 后再发布 `bff`）

## 变更摘要

1. 新增 `GET /api/bff/tickets/booking-window`（内部 `GET /api/order/runtime/tickets/booking-window`），按已发布 `miniProgram` 门票的有效 `visitStartAt/visitEndAt`、`saleStartAt/saleEndAt`、黑名单、特殊票种分流与实时扣除锁表占用后的可售库存最远日，动态计算预订页可选日历范围（**保底 60 天、上限 180 天**）。
2. 新增 `POST /api/bff/tickets/checkout/available-dates`（内部 `POST /api/order/runtime/tickets/checkout/available-dates`），按结算页已加购 `items[{productCode, skuId?, variantCode?, quantity}]`（1～20 项，同品同 SKU 自动合并数量）一次批量查询商品与已落库库存（禁止 N+1、不合成未落库日期），逐日输出交集可售态、券前票面汇总价 `totalPriceCent`、`minAvailableStock`、`reason` 及逐项 `items[]` 单价/余票（**跨度上限 180 天**）。
3. 将 `POST /api/bff/tickets/checkout/available-dates` 同步加入 `application.yml` 与 `MiniProgramSecurityProperties.java` 的免签名白名单 `excluded-paths`。
4. 增量修订（对齐 `cc086a2`、`ea1ba90`、`b01d526`）：
   - 将窗口与反查跨度上限由 365/370 天统一收口为 **180 天**；
   - 修复 `TicketRuntimeRepository.evaluateCheckoutItemRuleFailure` 中 `sameDayOnly` 与 `advanceOnly` 互斥关系（`当日票` 标记优先于 `doubleDay`，解决 `10943/10944/10945` 当天误判 `需提前一天购买`）；
   - 支持 3 对 2 日票（`10943↔10940`、`10944↔10941`、`10945↔10942`）跨日关联反查：纳入同一批商品/库存查询（零 N+1），`cursor == today` 时提前票切查配对当日票、`cursor > today` 时当日票切查配对提前票（按配对商品当日最低价可售 SKU 匹配，若配对商品不存在/未发布/非小程序渠道安全回退原项），`days[].items[]` 严格保持请求下标顺序并输出当日实际生效的 `productCode/skuId/priceCent`。

## 涉及接口

| 方法 | Path | 鉴权 | 请求 | 响应 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/tickets/booking-window` | 登录 | 无查询参数 | `ApiResponse<BookingWindowView>` |
| POST | `/api/bff/tickets/checkout/available-dates` | 登录（免签名只读 POST） | `{ items: [{ productCode, skuId?, variantCode?, quantity }], startDate?, endDate? }` | `ApiResponse<CheckoutAvailableDatesResponse>` |
| GET（内部） | `/api/order/runtime/tickets/booking-window` | 内部（BFF 转发） | 无查询参数 | `ApiResponse<TicketBookingWindowView>` |
| POST（内部） | `/api/order/runtime/tickets/checkout/available-dates` | 内部（BFF 转发） | `{ items, startDate?, endDate? }` | `ApiResponse<TicketCheckoutAvailableDatesResponse>` |

## 鉴权与签名规则

- `GET /api/bff/tickets/booking-window`：**`登录`**（须携带 `Authorization: Bearer <accessToken>`，GET 不要求签名；匿名返回 `401 AUTH_TOKEN_MISSING`）。
- `POST /api/bff/tickets/checkout/available-dates`：**`登录`**（须携带 `Authorization: Bearer <accessToken>`；已加入 `hellokitty.security.signature.excluded-paths` 与 `MiniProgramSecurityProperties.Signature.excludedPaths`，无需 `X-Timestamp`/`X-Nonce`/`X-Body-Sha256`/`X-Signature`；匿名返回 `401 AUTH_TOKEN_MISSING`）。

## 错误码约定

- `BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED`：`items` 为空或超过 20 项，或某项缺少 `productCode` / `quantity < 1`
- `BFF_TICKET_DATE_RANGE_INVALID`：日期格式非法、`endDate < startDate` 或跨度超过 180 天
- `BFF_TICKET_BOOKING_WINDOW_UNAVAILABLE`：BFF 调用 `order-service` 窗口接口失败
- `BFF_TICKET_CHECKOUT_DATES_UNAVAILABLE`：BFF 调用 `order-service` 结算日期反查接口失败

## 后端源码落点

### `hellokitty-park-order-service`
- `hellokitty-park-order-service/src/main/java/com/example/hellokitty/order/runtime/ticket/TicketBookingWindowView.java`
- `hellokitty-park-order-service/src/main/java/com/example/hellokitty/order/runtime/ticket/TicketCheckoutAvailableDatesRequest.java`
- `hellokitty-park-order-service/src/main/java/com/example/hellokitty/order/runtime/ticket/TicketCheckoutAvailableDatesResponse.java`
- `hellokitty-park-order-service/src/main/java/com/example/hellokitty/order/mapper/TicketRuntimeMapper.java`
- `hellokitty-park-order-service/src/main/resources/mapper/TicketRuntimeMapper.xml`
- `hellokitty-park-order-service/src/main/java/com/example/hellokitty/order/runtime/ticket/TicketRuntimeRepository.java`
- `hellokitty-park-order-service/src/main/java/com/example/hellokitty/order/runtime/ticket/TicketRuntimeService.java`
- `hellokitty-park-order-service/src/main/java/com/example/hellokitty/order/runtime/controller/TicketRuntimeController.java`

### `hellokitty-park-bff-service`
- `hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/ticket/BffTicketRecords.java`
- `hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/client/OrderClient.java`
- `hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/controller/ticket/BffTicketController.java`
- `hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/security/MiniProgramSecurityProperties.java`
- `hellokitty-park-bff-service/src/main/resources/application.yml`

## 前端影响与联调说明

- 所有既有门票接口（`products`、`calendar`、`calendar-batch`、`quote`、`orders/confirm`、`orders`）无任何行为或字段变更，老版本小程序零影响。
- 小程序分支 `feature/mp-ticket-booking-window-20261225` 在生产发布 `order` 与 `bff` 后，可将 `TICKET_DATE_WINDOW_MOCK_ENABLED` 切为 `false` 接入真实接口；切换游玩日期确认后仍继续走 `POST /api/bff/orders/confirm` 计算最终券后实付价。

## 验证记录

- 本地 `order-service` 单测：`TicketRuntimeBookingWindowAndCheckoutDatesTest`（覆盖 TC-01～TC-06、TC-09～TC-13、配对缺失回退与无 N+1 查询）、`TicketRuntimeMapperXmlTest`（含 `findMaxSaleableVisitDate` SQL 校验）、`TicketRuntimeControllerPastVisitDateTest`、`TicketRuntimeControllerPurchaseDateTest`、`TicketRuntimeRepositoryInventoryUsageTest` 全部通过。
- 本地 `bff-service` 单测：`BffTicketControllerTest`、`ApiSignatureServiceTest`（覆盖 TC-07 默认白名单免签名校验）及全量 BFF 单测通过。
- 运行态发布：按契约流程仅提交推送 `uat` 与 `prod`，待按顺序发布生产 `hellokitty-park-order-service` → `hellokitty-park-bff-service` 后回填生产实测样本。
