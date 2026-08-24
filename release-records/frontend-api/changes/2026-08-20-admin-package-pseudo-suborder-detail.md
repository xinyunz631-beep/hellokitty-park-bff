# 2026-08-20 管理端订单详情展示套餐伪子单明细和跟踪

## 背景

控制台订单详情只渲染 `items[]` 主商品一行，1088 家庭套餐的 7 个子项、二维码和发券/出票跟踪都看不到。伪子单只存在于 `park_package_fulfillment`，不要再拆真实 `park_order`。

## 影响接口

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/admin-config/orders/{id}` | 管理端鉴权 | 套餐单额外返回 `packageItems[]`/`packageDetail`；`operationLogs[]` 补各子项发券/出票/核销 |
| GET | `/api/admin-config/orders/{id}/timeline` | 管理端鉴权 | 新增 `eventType=packageItem` 事件，对应各伪子项履约跟踪 |

无新增路径。

## 字段约定

`packageItems[]` 与 `packageDetail.items[]` 同一批数据。每项：

- 身份：`subOrderNo`、`pseudoSubOrder=true`、`itemNo`、`itemType`、`itemTypeText`、`itemName`、`quantity`、`usedQuantity`
- 履约：`fulfillmentType`、`fulfillmentTypeText`、`verifySource`、`status`=`UNUSED/PARTIAL/USED/FAILED`、`statusText`、`trackText`
- 二维码：`qrCodePayload`、`codeImage`、`qrImage`、`qr.{source,qrCodePayload,codeImage,qrImage,ticketStatus}`。券项 `source=COUPON`；门票/APK 项共用主单智游宝码 `source=PARENT_TICKET`
- 券：`couponNo`，控制台可跳会员券实例

主商品继续只在 `items[]` 一行。伪子项不要塞进 `items[]`，避免搅售后/退款数量。

`operationLogs[]` 在支付成功后追加「套餐发券 / 套餐出票 / 套餐出票失败 / 套餐子项已核销」。时间线同口径，`eventType=packageItem`，`bizNo` 为伪子单号。

## 前端影响

- hkp-admin 订单详情在商品表下增加「套餐明细」表，读 `packageItems[]`：商品、类型、数量、履约方式、状态、券号/二维码、伪子单号。
- 操作记录直接消费后端补齐的 `operationLogs[]`；订单时间线会多出 `packageItem` 事件。
- 不要把伪子项写进 `items[]`。本轮不改 `hkp-mp`。
