# 2026-08-24 订单详情去掉套餐重复票码图

## 背景

列表瘦身后，套餐订单详情 `GET /api/bff/orders/{orderNo}` 仍经常返回约 2.6MB。小程序详情只读顶层 `ticketVouchers`，但响应里 `packageItems` 又把同一批智游宝图复制一遍，且 `codeImage`/`qrImage` 各存一份相同 base64。

## 变更

- 订单详情的 `packageItems[]` / `packageDetail.items[]` 与列表一样不再带 `qrImage`/`codeImage`/`ticketVouchers`/`product`/`notice`
- 顶层 `ticketVouchers[]` 仍带入园码图；若 `qrImage` 与 `codeImage` 相同，只保留 `codeImage`
- `GET /api/bff/orders/{orderNo}/package-items/{itemNo}` 不变，点进子项仍有码

## 前端

订单详情入园码继续读 `ticketVouchers[].codeImage` 或 `qrImage`。套餐子项码走子项详情接口，不要依赖订单详情里的 `packageItems[].qrImage`。
