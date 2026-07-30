# 退款态票码：混合单灰显保留图，纯门票隐藏码

- 日期：2026-07-30
- 影响端：小程序、hkp-mp（**前端无需改代码**，兼容现有灰显逻辑）
- 变更类型：行为调整 / 兼容现有前端
- 接口：
  - `GET /api/bff/orders/{orderNo}`
  - `GET /api/bff/orders/{orderNo}/detail`

## 行为变化（按订单商品组成）

退款申请中 / 退款处理中 / 退款成功时：

1. **同时有快速通 + 门票类 / 年卡**
   - `ticketVouchers[]` 仍返回伴行凭证与快速通（年卡含智游宝码时一并保留）
   - **保留** `codeImage/qrImage`，供左右滑动
   - `ticketStatus`：申请中/处理中为中文 `退款中`；终态为 `REFUNDED`
   - 额外标记 `codeScanEnabled=false`、`codeImageDisabled=true`（前端可不读）
   - 兼容小程序现有 `isDisabledTicket`：`statusText` 含「退款」时二维码灰显

2. **只有门票类或只有年卡（无快速通）**
   - 清空 `codeImage/qrImage/qrCodeUrl`（及无文本票码时的 `qrCodePayload`）
   - 小程序 `isDisplayableTicketVoucher` 过滤后不展示二维码卡片

## 前端影响

- **无需改小程序**：继续按现有逻辑渲染即可。
- 混合单退款态会看到两张灰显码；纯门票退款态不展示码。

## 发布

- 后端模块：`hellokitty-park-order-service`
- 不需要数据库迁移。

## 验证

- `detailShouldHideTicketCodeImageWhenRefundApplicationPendingForTicketOnly`
- `detailShouldKeepDisabledImagesForMixedFastPassAndTicketWhenRefundPending`
- `detailShouldKeepDisabledImagesForMixedFastPassAndTicketWhenRefunded`
- `detailShouldKeepDisabledImagesForMixedFastPassAndAnnualCardWhenRefundPending`
- `detailShouldHideTicketCodeImageWhenRefundedWithoutBackfill`
