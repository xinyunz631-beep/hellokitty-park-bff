# 小程序当日票按当前日期滚动展示

## 基本信息

- 日期：2026-07-08
- 分支：uat
- 提交：见本次提交
- 发布环境：生产
- 影响端：小程序 / hkp-admin
- 变更类型：行为变更

## 背景

当日票商品已经同步到新系统，但商品和库存如果只固定到 2026-07-08，次日不会自动切到 2026-07-09；如果直接把未来库存打开，又会导致“当日票”和普通预售票在当前日同时展示。

## 变更摘要

- `GET /api/bff/tickets/products` 透传到 order-service 的 `visitDate` 继续保持不变。
- order-service 商品列表增加当前日互斥规则：
  - `productType=sameDay` 或 `badgeText=当日票` 的商品，仅当 `visitDate = CURRENT_DATE` 时展示。
  - 当前日下，普通 `singleDay/night` 预售票不与当日票同屏展示。
  - 非当前日下，隐藏当日票，展示普通预售票。
- 下单目录查询 `findTicketItem` 同步使用相同规则，避免前端列表隐藏后仍可用未来日期提交当日票。

## 前端影响

- 路径、入参、响应字段不变。
- 前端继续按选中游玩日期传 `visitDate`。
- hkp-admin 需要把 `sameDay` 显示为“当日票”，并在商品列表/详情中按当前日期展示当日票的售卖和游玩日期。

## 发布验证

- 待发布模块：`hellokitty-park-order-service`。
- 发布后复验：
  - `GET /api/bff/tickets/products?size=100&visitDate=2026-07-08`：当前日展示当日票。
  - 次日 `GET /api/bff/tickets/products?size=100&visitDate=2026-07-09`：应自动展示当日票，不再固定 2026-07-08。
  - 选择非当前日期时：隐藏当日票，展示普通预售票。
- 本地验证：
  - `mvn -q -pl hellokitty-park-order-service -am -Dtest=TicketRuntimeMapperXmlTest,OrderCatalogMapperXmlTest -Dsurefire.failIfNoSpecifiedTests=false test`
