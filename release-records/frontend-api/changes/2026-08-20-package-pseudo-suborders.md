# 2026-08-20 套餐改为伪子单：明细带二维码、状态和商品详情

## 背景

1088 家庭套餐不要再拆真实 `park_order` 子单。订单明细按套餐子项展示伪子订单：每项有二维码和状态；点击商品进入该子项/券/票详情。小程序「我的订单」只保留一张套餐主单。本轮不改 `hkp-mp`。该记录覆盖并作废 [2026-08-20-package-child-orders-in-list.md](2026-08-20-package-child-orders-in-list.md)。

## 影响接口

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/bff/orders`、`/api/bff/orders/page` | 登录 | 只返回套餐主单；`parent_order_no IS NULL`。历史已拆真实子单也不进列表 |
| GET | `/api/bff/orders/{orderNo}` | 登录 | `packageDetail.items[]` 为伪子单：二维码、状态、商品快照 |
| GET | `/api/bff/orders/{orderNo}/package-items/{itemNo}` | 登录 | 新增。点击套餐明细商品进入伪子单详情。找不到返回 `ORDER_PACKAGE_ITEM_NOT_FOUND` |
| GET | `/api/bff/member/coupons/{couponNo}` | 登录 | 券类伪子单可继续跳券详情；`detailKind=COUPON` 时 `couponDetailPath` 指向此路径 |
| GET | `/api/bff/tickets/products/{productCode}` | 登录 | 门票类伪子单可继续跳商品详情；`productDetailPath` 指向此路径 |

## 字段约定

真实订单只有 1 条：`orderType=package`，`parentOrderNo` 为空。伪子单号 `subOrderNo={parentOrderNo}#{itemNo}`，只存在于 `park_package_fulfillment`，不是独立 `park_order`。

`packageDetail.items[]` / 伪子单详情每项：

- 身份：`subOrderNo`、`pseudoSubOrder=true`、`itemNo`、`itemType`、`itemName`、`quantity`、`usedQuantity`
- 状态：`status`=`UNUSED/PARTIAL/USED`，`statusText`，`qrDisplayStatus`=`ACTIVE/GRAY`
- 二维码：`qrCodePayload`、`codeImage`、`qrImage`，以及 `qr.{source,qrCodePayload,codeImage,qrImage,displayStatus}`。券项 `qr.source=COUPON`、payload 为券号；门票项共用主单智游宝码 `qr.source=PARENT_TICKET`；速享/见面会/剧场为本地快速通独立码 `qr.source=LOCAL_FAST_PASS`（见 [2026-08-24-package-local-fast-pass-qr.md](2026-08-24-package-local-fast-pass-qr.md)）
- 点击详情：`detailKind`=`COUPON/TICKET/SERVICE`，`detailPath`、`couponNo`、`productCode`、`product{title,coverImage,usageInstructionHtml,...}`

列表不返回码图，只保留状态和 `qrCodePayload`；订单详情返回码图。全部子项 `USED` 后主码 `qrDisplayStatus=GRAY`。

## 前端影响

- 小程序「我的订单」一套餐购买后仍只显示「家庭套餐1088元」一张，不要再按 7 张子单渲染。
- 订单明细读 `packageDetail.items[]`：展示每项二维码和状态；点击商品请求 `GET /api/bff/orders/{orderNo}/package-items/{itemNo}`，券/票也可走 `couponDetailPath`/`productDetailPath`。
- 不要把 `productType=package` 主单和 combo 套票混用。本轮不改 `hkp-mp`。
