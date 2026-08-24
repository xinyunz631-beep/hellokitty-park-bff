# 2026-08-24 套餐速享/见面会/剧场改为本地快速通独立二维码

## 背景

跨业态套餐里设备速享、见面会、剧场原先配置为 `APK`「扫主码核销」，依赖智游宝门票主二维码。业务要求与独立快速通一致：各自出本地快速通二维码，由 APK 扫子项码核销，不再挂主码。

## 变更

- 套餐子项 `FAST_PASS` / `MASCOT` / `THEATER` 默认履约改为 `LOCAL_FAST_PASS`
- 支付成功后为上述子项生成本地票实例与二维码（`admin_ticket_instance` + `park_order_fulfillment` vendor=LOCAL），伪子单 payload 带独立 `qrCodePayload` / `codeImage`，`qrSource=LOCAL_FAST_PASS`
- 仅 `ZHIYOUBAO` 门票子项继续共用主单智游宝码；门票出票失败不再把速享/见面会/剧场标红
- 管理端保存时，上述子项若仍填 `APK` 会归一为 `LOCAL_FAST_PASS`

## 接口

| 方法 | 路径 | 变化 |
| --- | --- | --- |
| GET | `/api/bff/orders/{orderNo}` | `packageDetail.items[]` 中速享/见面会/剧场不再 `qr.source=PARENT_TICKET`，改为本地快速通码 |
| GET | `/api/bff/orders/{orderNo}/package-items/{itemNo}` | 同上；`fulfillmentType` 为 `LOCAL_FAST_PASS` |
| 管理端票务商品保存 | `/api/admin-config/ticket/products**` | 套餐子项履约枚举新增 `LOCAL_FAST_PASS`；默认值调整 |

## 前端影响

- 小程序订单明细：速享/见面会/剧场展示各自二维码，不要再复用主票码
- 管理端套餐配置：展示「本地快速通出码」；历史 `APK` 配置保存后会写成 `LOCAL_FAST_PASS`
- 不改 `hkp-mp` 字段契约名；只改履约行为与码来源

## 发布模块

- `order`
- `admin-config`
