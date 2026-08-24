# 2026-08-24 套餐门票/快速通按张返回多码

## 背景

家庭套餐（2 大 1 小）智游宝已出 3 张票，但套餐项详情仍按单一 `codeImage` 返回；且 `codeImage` 可能是裸 base64（无 `data:image/...;base64,` 前缀），前端图片解析失败显示破图。快速通原先 1 个码 `totalNum=3`，业务要求也按 3 张独立票展示。

曾短暂把 `quantity` 写成券张数（门票变成 x3），与「家庭套餐份数=1」语义冲突，已改回。

## 变更

- 门票子项：从主单智游宝履约的 `shortLinkCodes.items[]` 展开为 `ticketVouchers` / `tickets`（通常 3 条）
- `quantity`：**保持套餐子项配置份数**（家庭门票=1；快速通配置几份就是几）
- 新增 `voucherCount`：等于 `ticketVouchers.length`，表示可核销码张数
- `codeImage` / `qrImage` 统一补全 data URI 前缀，兼容 http(s) URL
- 顶层 `codeImage` / `qr` 仍是首张码（兼容旧前端）；完整多码只在 `ticketVouchers[]`
- 快速通/见面会/剧场：支付后按子项 `quantity` 各出一张本地码（`totalNum=1`）

## 接口

| 方法 | 路径 | 变化 |
| --- | --- | --- |
| GET | `/api/bff/orders/{orderNo}` | `packageDetail.items[]` 增加 `ticketVouchers`、`tickets`、`voucherCount`；`quantity` 仍为子项份数 |
| GET | `/api/bff/orders/{orderNo}/package-items/{itemNo}` | 同上；核销区必须遍历 `ticketVouchers[]` |

## `ticketVouchers[]` 字段

- `source`：`ZHIYOUBAO` / `LOCAL`
- `codeImage` / `qrImage`：可直接给 `<image>` 的 data URI 或 URL
- `qrCodePayload` / `ticketCode` / `voucherCode` / `subOrderCode`
- `ticketStatus`、`usedNum`、`totalNum`、`productName`

## 前端影响

- **多码展示**：必须遍历 `ticketVouchers`（或 `tickets`）；只读顶层 `codeImage`/`qr` 只会看到 1 张
- **数量文案**：标题/明细右侧的 `xN` 用 `quantity`（门票家庭份应为 `x1`）；不要用 `ticketVouchers.length` 当购买份数
- 需要展示「共几张码」时用 `voucherCount` 或 `ticketVouchers.length`
- **历史订单**：门票发布后可读已落库短链码；快速通若仍是「1 码 3 次」需新单或修数后才是 3 张独立码

## 发布模块

- `order`
