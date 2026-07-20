# 2026-07-20 小程序 combo 套餐按 visitDate 与 dayMode 分流

## 背景

暑期 combo 套餐「当日」与「2日」在 `visitDate=今天` 时同时出现。根因是列表/下单目录的 visitDate 过滤仅排除 `singleDay/doubleDay/night`，`productType=combo` 且 `sku_rules.dayMode=doubleDay` 的 2 日套餐仍可在当天售卖。

## 影响接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/bff/tickets/products` | 列表按 `visitDate` 对 combo `dayMode` 分流；前端路径/入参不变 |
| POST | `/api/bff/orders/confirm`、统一下单 | 下单目录 `findTicketItem` 同步同一规则，避免列表隐藏后仍可提交 |

## 行为说明

- `badgeText=当日票` / `productType=sameDay` / `combo + dayMode=sameDay`：仅 `visitDate=CURRENT_DATE` 可见；未来日期不展示。
- `combo + dayMode=doubleDay`：与成人预售 `singleDay/doubleDay` 一致，当天不可见，仅非当天可见。
- 无字段变更；hkp-mp / hkp-admin 无需改路径或入参。

## 数据

- V105 种子副标题改为纯组成文案（去掉「仅当天可购」「短信凭证」）；2 日套餐 `daily_sale_end_time=16:00` 与成人票一致。

## 验证

- `TicketRuntimeMapperXmlTest`、`OrderCatalogMapperXmlTest` 断言 combo dayMode 分流 SQL
- 发布 `order` 后：今天只见当日套餐，明天/后续只见 2 日套餐
