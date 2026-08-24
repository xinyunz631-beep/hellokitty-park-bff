# 2026-08-24 套餐门票/快速通按张返回多码

## 背景

家庭套餐（2 大 1 小）智游宝已出 3 张票，但套餐项详情仍按 `quantity=1` + 单一 `codeImage` 返回；且 `codeImage` 可能是裸 base64（无 `data:image/...;base64,` 前缀），前端图片解析失败显示破图。快速通原先 1 个码 `totalNum=3`，业务要求也按 3 张独立票展示。

## 变更

- 门票子项：从主单智游宝履约的 `shortLinkCodes.items[]` 展开为 `ticketVouchers` / `tickets`（通常 3 条），`quantity` 与张数对齐
- `codeImage` / `qrImage` 统一补全 data URI 前缀，兼容 http(s) URL
- 门票主码 `qr.source=PARENT_TICKET` 只取智游宝码，不再误取本地快速通首码
- 快速通/见面会/剧场：支付后按子项 `quantity` 各出一张本地码（`totalNum=1`），详情同样返回多条 `ticketVouchers`

## 接口

| 方法 | 路径 | 变化 |
| --- | --- | --- |
| GET | `/api/bff/orders/{orderNo}` | `packageDetail.items[]` 增加/完善 `ticketVouchers`、`tickets`；有多码时 `quantity=ticketVouchers.length` |
| GET | `/api/bff/orders/{orderNo}/package-items/{itemNo}` | 同上；核销区按 `ticketVouchers[]` 渲染多张码 |

## `ticketVouchers[]` 字段

- `source`：`ZHIYOUBAO` / `LOCAL`
- `codeImage` / `qrImage`：可直接给 `<image>` 的 data URI 或 URL
- `qrCodePayload` / `ticketCode` / `voucherCode` / `subOrderCode`
- `ticketStatus`、`usedNum`、`totalNum`、`productName`

## 前端影响

- 套餐项详情优先遍历 `ticketVouchers`（或 `tickets`）展示多码；不要只读顶层单一 `codeImage`
- `quantity` 在有券列表时表示张数，不再固定为套餐子项配置的 1
- **历史订单**：门票侧发布后即可读出已落库的 3 张智游宝短链码；快速通若仍是「1 码 3 次」，需重新下单才会变成 3 张独立码

## 发布模块

- `order`
