# 2026-08-24 订单列表去掉套餐票码图

## 背景

小程序 `GET /api/bff/orders/page` 一页 10 条经常返回 2～9MB，因为套餐子项把智游宝 `qrImage`/`codeImage` base64 打进了列表。

## 变更

列表（`/api/bff/orders`、`/api/bff/orders/page`）套餐字段改为轻量：

- 仍返回 `packageItems[]` / `packageDetail.items[]` 的名称、状态、`statusText`、退款标记
- **不再**返回 `qrImage`、`codeImage`、`ticketVouchers`、`tickets`、`product`、`notice`
- `packageDetail` 只保留标题和履约摘要（`productTitle`、`qrDisplayStatus`、`allFulfilled` 等）
- 详情 `GET /api/bff/orders/{orderNo}` 和套餐子项详情不变，票码图仍在详情里

## 前端

订单列表不要依赖列表接口里的入园码图。需要展示码时走详情或 `/package-items/{itemNo}`。
