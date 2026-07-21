# 2026-07-20 门票预订 Tab 分区 displaySection

## 背景

hkp-admin `9a6e7b1` 要求小程序门票预订页 Tab 分区成为接口事实源。完整 `GET /api/bff/tickets/booking-page` 的 `sections[]` 仍属后续能力；本轮先按契约短期兼容方案，在现有商品列表/详情补齐非空 `displaySection`。

## 影响接口

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/bff/tickets/products` | 登录 | 每个商品新增非空 `displaySection` |
| GET | `/api/bff/tickets/products/{productCode}` | 登录 | 同上 |

## 字段约定

`displaySection`：

| 字段 | 类型 | 规则 |
| --- | --- | --- |
| `key` | string | 稳定分区编码：`ticket` / `combo` / `annualPass` / `fastPass`；未知分区保留原 `categorySection` |
| `title` | string | 业务标题：门票 / 套餐 / 年卡 / 快速通；未知分区暂回 key |
| `sortOrder` | integer | Tab 顺序：combo=10、ticket=20、annualPass=30、fastPass=40；未知分区 900（2026-07-21 起套餐优先） |
| `badge` | object/null | 本期默认 `null` |

归一规则：

- `productType/categorySection=combo` → `combo`
- `fastPass` → `fastPass`
- `annualPass/annualCard` → `annualPass`
- 其余票务类分区（含 `sameDay/doubleDay/parentChild` 等）→ `ticket`
- 同一 `key` 的元数据由 BFF/order 层统一生成，避免前端猜标题

## 前端影响

- hkp-mp：可按 `displaySection.key` 去重、按 `sortOrder` 排序并原样展示 `title/badge`；落地后删除固定「门票/年卡/快速通」数组与枚举翻译
- 本轮不要求小程序发版也可先兼容读取新字段

## 验证

- `TicketProductDisplaySectionTest` 覆盖已知分区、业务类型优先、未知分区保留
- `mvn -pl hellokitty-park-order-service,hellokitty-park-bff-service -am -DskipTests compile`
