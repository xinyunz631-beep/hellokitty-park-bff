# 票务库存查询忽略分页，按日期范围返回整段日历

日期：2026-09-17

## 背景

价格库存页列表和批量都走 `GET /api/admin-config/ticket/inventory`。前端会带 `current/page/pageSize/size=10`，后端原先按分页截断，批量提交只拿到当前页那几天。筛选 `startDate=2026-11-16&endDate=2026-12-31` 时，11-26 之后不会被改到。hkp-admin 不改。

## 变更

| 端 | 方法 | 路径 | 说明 |
| --- | --- | --- | --- |
| 后端管理平台 | GET | `/api/admin-config/ticket/inventory` | 忽略 `page/current/size/pageSize`，按 `productId + startDate + endDate` 返回区间内全部日历行 |
| 后端管理平台 | POST | `/api/admin-config/ticket/inventory/batch` | 仍收 `items[]`。若同时带 `productId + startDate + endDate`，也按日期范围覆盖已生成库存 |

日期跨度最大仍是 370 天。未落库日期继续合成展示行，批量仍只更新已生成记录。

## 前端影响

- 无需改 hkp-admin。继续传 `pageSize=10` 也可以。
- `list[]` / `total` 会是日期范围内的全部行，批量用当前查询结果即可覆盖 11-16 到 12-31。
- 表格可能一次画出整段日期，这是后端故意忽略分页。

## 验证

- `GET /api/admin-config/ticket/inventory?productId=HKP-PKG-FAMILY-1088&startDate=2026-11-16&endDate=2026-12-31&page=1&pageSize=10` 返回条数应大于 10，包含 11-26、12-31。
- 批量改价后，原第二页日期也是新价格。
- 本地 `TicketAdminRepositoryTest`：`findInventoryDaysShouldIgnorePageSizeAndReturnFullDateRange`、`updateInventoryBatchByDateRangeShouldIgnorePagedItems`。
