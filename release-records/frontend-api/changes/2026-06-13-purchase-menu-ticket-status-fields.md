# 小程序购票兼容接口补充票务状态字段

日期：2026-06-13

## 影响范围

- 小程序购票兼容 BFF：`GET /api/bff/purchase/menus`
- 小程序购票兼容 BFF：`GET /api/bff/purchase/menus/{menuNo}`

## 变更内容

- `PurchaseMenuItemView` 追加以下可空字段：
  - `productType`
  - `categorySection`
  - `publishStatus`
- `sceneType=TICKET` 时，BFF 从票务商品映射旧购票菜单项，并把票务商品的 `productType/categorySection/publishStatus` 原样带出。
- 非票务普通菜单配置没有对应票务商品，以上字段返回 `null`。

## 前端影响

- 仍使用旧 `/api/bff/purchase/menus?sceneType=TICKET` 的小程序页面，也可以识别快速通：
  - `productType=fastPass`
  - `categorySection=fastPass`
- 前端可读取 `publishStatus`，对 `draft`、`pendingReview` 商品展示待上线或禁用购买入口。
- 新票务商品接口 `/api/bff/tickets/products` 不受影响，仍返回完整 `BffTicketProductView`。

## 鉴权和错误码

- 鉴权规则不变，仍需要小程序登录 token。
- 本次没有新增错误码。

## 验证

- 本地验证：`~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-bff-service,hellokitty-park-admin-config-service,hellokitty-park-menu-service -am compile` 通过。
