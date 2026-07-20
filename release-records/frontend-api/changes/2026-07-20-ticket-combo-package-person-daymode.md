# 2026-07-20 暑期 combo 套餐人数放大出票与 dayMode 藏码

## 背景

扩现有 `productType=combo` 套票能力：SKU 增加亲子/家庭人数与当日/双日模式；智游宝出票 quantity 按套餐人数放大；双日套餐沿用短信凭证并隐藏小程序二维码。

## 影响接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET/POST/PUT | `/api/admin-config/ticket/products**` | `skuRules` 新增 `packagePersonCount` / `packageComposition` / `dayMode`；`productType=combo` 必填并校验 |
| GET | `/api/bff/tickets/products`、`/api/bff/tickets/products/{productCode}` | 商品 `skuRules` 可能透出上述套餐字段 |
| GET | `/api/bff/orders**` | 订单项快照含上述字段；`productType=combo` 且 `dayMode=doubleDay` 时不返回对应 `ticketVouchers[]` |

## 字段约定

- `packagePersonCount`：套餐人数，亲子=2、家庭=3；combo 必填，须为 ≥2 的正整数
- `packageComposition`：如 `成人×1,儿童×1` / `成人×2,儿童×1`
- `dayMode`：`sameDay` | `doubleDay`；当日套餐仍用 `badgeText=当日票` 仅当天展示；列表/下单目录按 `visitDate` 对 combo `dayMode` 分流（`sameDay` 仅当天，`doubleDay` 仅非当天）
- 智游宝出票：`combo` 且存在 `packagePersonCount` 时 `quantity = 购买份数 × packagePersonCount`；普通票不变
- 藏码判断：除 `productType=doubleDay` 外，`productType=combo && dayMode=doubleDay` 也隐藏二维码（认订单项快照）

## 前端影响

- hkp-admin：票务商品表单可读写套餐 SKU 三字段；combo 保存缺字段会返回 `ADMIN_TICKET_COMBO_*`
- hkp-mp：列表/详情可读组成文案；双日套餐继续兼容空 `ticketVouchers`，无需改路径；选今天只见当日套餐，选未来日只见 2 日套餐

## 数据

- Flyway `V105__seed_summer_combo_package_tickets.sql` 种子 4 条 draft 商品（亲子/家庭 × 当日/2日），含智游宝商品编码与价格（分）；subtitle 为纯组成文案，`daily_sale_end_time=16:00`
- 发布后需运营补库存日历并发布商品

## 验证

- admin-config / order 定向单测：combo 校验、quantity 放大、combo+dayMode 藏码、visitDate 分流 MapperXmlTest
- 本地 `mvn -pl hellokitty-park-admin-config-service,hellokitty-park-order-service,hellokitty-park-bff-service -am compile` 与定向 test
