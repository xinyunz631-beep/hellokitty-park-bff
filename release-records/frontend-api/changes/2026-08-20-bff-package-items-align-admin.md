# 2026-08-20 小程序订单套餐子项与控制台对齐

## 背景

控制台订单详情已按伪子单展示套餐 7 子项（`packageItems[]`，`subOrderNo={主单号}#{itemNo}`）。小程序接口原先只把同一批数据放在 `packageDetail.items[]`，字段也不完全对齐。本轮不改 `hkp-mp`，发布后由前端按同一概念解析。

## 影响接口

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/bff/orders`、`/api/bff/orders/page` | 登录 | 套餐主单额外返回顶层 `packageItems[]`，与 `packageDetail.items[]` 同一批伪子单；列表不带码图 |
| GET | `/api/bff/orders/{orderNo}`、`/api/bff/orders/{orderNo}/detail` | 登录 | 同上，详情带码图、`trackText`、出票失败态 |
| GET | `/api/bff/orders/{orderNo}/package-items/{itemNo}` | 登录 | 点击套餐子项进入伪子单详情，字段与 `packageItems[]` 单项一致 |

无新增路径。`items[]` 仍只有主套餐一行，不要把伪子项混进售后退款行。

## 字段约定

与控制台同一概念。真实订单只有 1 条：`orderType=package`。伪子单号 `subOrderNo={parentOrderNo}#{itemNo}`，只存在于 `park_package_fulfillment`。

顶层 `packageItems[]` = `packageDetail.packageItems[]` = `packageDetail.items[]`。每项：

- 身份：`subOrderNo`、`pseudoSubOrder=true`、`itemNo`、`itemType`、`itemTypeText`、`itemName`、`quantity`、`usedQuantity`
- 履约：`fulfillmentType`、`fulfillmentTypeText`、`verifySource`、`verifySourceText`、`status`=`UNUSED/PARTIAL/USED/FAILED`、`statusText`、`trackText`
- 二维码：`qrCodePayload`、`codeImage`、`qrImage`、`qrDisplayStatus`、`qr.{source,qrCodePayload,codeImage,qrImage,displayStatus}`。券项 `source=COUPON`；门票/APK 项共用主单智游宝码 `source=PARENT_TICKET`
- 点击：`detailKind`=`COUPON/TICKET/SERVICE`，`detailPath`、`couponDetailPath`、`productDetailPath`、`product{...}`

智游宝出票失败时，门票/APK 子项 `status=FAILED`，`trackText` 带失败原因，主码 `qrDisplayStatus=GRAY`。

## 前端影响

- 「我的订单」列表仍只渲染一张套餐主单，不要按 7 张真实子单拆。
- 订单明细读顶层 `packageItems[]`（或 `packageDetail.items[]`）：展示子订单号、状态、二维码/券号；点击走 `detailPath`。
- 本轮不改 `hkp-mp`。发布 UAT 后由前端解析。
