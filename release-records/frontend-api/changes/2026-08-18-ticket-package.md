# 2026-08-18 跨业态门票套餐 productType=package

## 背景

会员小程序新增 1088 元家庭套餐，与现网 `combo` 套票完全独立。控制台可配置套餐及 7 个子项；支付成功后按子项履约并写成伪子单（不拆真实 `park_order`），虚拟商品发会员券，门票走智游宝主二维码。本轮不改 `hkp-mp`。

## 影响接口

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/bff/tickets/products` | 登录 | 新增 `productType=package` 分区；当天 `visitDate` 过滤套餐 |
| GET | `/api/bff/tickets/products/{productCode}` | 登录 | 套餐商品额外返回 `packageItems[]`/`packageInfo` |
| GET | `/api/bff/tickets/packages/{productCode}` | 登录 | 新增套餐专用详情，登录 GET 不签名 |
| POST | `/api/bff/tickets/products/calendar-batch` | 登录 | 套餐当天日历 `NOT_SALEABLE`，原因「需提前一天购买」 |
| GET | `/api/bff/orders**` | 登录 | 主单新增 `orderType/qrDisplayStatus/packageDetail`；伪子单挂在 `packageDetail.items[]`，真实子单不进小程序列表 |
| GET | `/api/bff/orders/{orderNo}/status-snapshot` | 登录 | 新增 `orderType/qrDisplayStatus/packageSummary` |
| GET/POST/PUT | `/api/admin-config/ticket/products**` | 管理端鉴权 | 新增 `productType=package` 与 `packageItems[]` |
| GET | `/api/admin-config/orders` | 管理端鉴权 | `productType` 筛选支持 `package` |

## 字段约定

`displaySection`：`key=package`，`title` 复制持久化 `classifyName`（种子「套餐」），`sortOrder=15`。

`packageItems[].itemType`：`DINING/TICKET/PHOTO/FAST_PASS/MASCOT/THEATER/MALL_COUPON`。

`packageItems[].fulfillmentType`：`MEMBER_COUPON` 发券 POS 核销，`ZHIYOUBAO` 出主码，`LOCAL_FAST_PASS` 本地快速通独立码（速享/见面会/剧场），历史 `APK` 扫主码已废弃并归一为 `LOCAL_FAST_PASS`。

套餐下单错误码：

- `ORDER_PACKAGE_ADVANCE_PURCHASE_REQUIRED`
- `ORDER_PACKAGE_ITEM_SOLD_OUT`
- `ORDER_PACKAGE_TRAVELER_INVALID`
- `ORDER_PACKAGE_SALE_ENDED`
- `ORDER_PACKAGE_PARTIAL_USED_REFUND_FORBIDDEN`

控制台错误码：`ADMIN_TICKET_PACKAGE_ITEMS_REQUIRED` / `ADMIN_TICKET_PACKAGE_ITEM_TYPE_INVALID` / `ADMIN_TICKET_PACKAGE_FULFILLMENT_INVALID` / `ADMIN_TICKET_PACKAGE_COUPON_REQUIRED` / `ADMIN_TICKET_PACKAGE_ITEM_NO_DUPLICATE`。

## 前端影响

- hkp-admin：票种规则步骤可配置套餐 7 子项；类型选「套餐」时分区强制 `package`。
- hkp-mp：本轮不改代码。落地后按 `displaySection.key=package` 渲染独立 Tab，详情读 `packageInfo`，订单详情读 `packageDetail`/`qrDisplayStatus`。
- 不要把 `package` 当成 `combo`。

## 验证

- `TicketProductDisplaySectionTest` 4 个用例通过，覆盖 `package` 分区 key/`sortOrder=15`
- `mvn -pl hellokitty-park-admin-config-service,hellokitty-park-order-service,hellokitty-park-promotion-service,hellokitty-park-bff-service -am -DskipTests compile` 通过
- 需执行 admin-config `V116`、order `V7`
