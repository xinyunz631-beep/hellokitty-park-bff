# 小程序票务商品展示状态放开

日期：2026-06-13

## 影响范围

- 小程序票务 BFF：`GET /api/bff/tickets/products`
- 小程序票务 BFF：`GET /api/bff/tickets/products/{productCode}`
- 小程序购票兼容 BFF：`GET /api/bff/purchase/menus`
- 小程序购票兼容 BFF：`GET /api/bff/purchase/menus/{menuNo}`
- 后台内部只读接口：`GET /api/admin-config/mini-program/tickets/products`
- 后台内部只读接口：`GET /api/admin-config/mini-program/tickets/products/{productCode}`

## 变更内容

- 小程序票务列表和详情不再只返回 `published` 商品。
- 只要商品渠道包含 `miniProgram`，且发布状态为 `draft`、`pendingReview`、`published`，小程序列表和详情即可读取。
- `offline`、`archived` 商品仍不对小程序展示。
- 票务库存日历允许读取 `draft`、`pendingReview`、`published` 小程序可见商品；`draft`、`pendingReview` 商品返回空分页，只有 `published` 商品返回 `onSale` 日历行。
- BFF 票务报价仍只允许 `published` 商品，非发布商品返回 `BFF_TICKET_PRODUCT_NOT_ON_SALE`。
- 兼容旧小程序购票列表：`/api/bff/purchase/menus?sceneType=TICKET` 改为从小程序票务商品接口映射返回；非 `TICKET` 场景仍走 `menu-service`。
- 兼容旧小程序购票详情：`/api/bff/purchase/menus/{menuNo}` 优先按票务商品 `productCode` 返回映射结果，未命中时回退 `menu-service`。
- 旧购票兼容接口的 `PurchaseMenuItemView` 同步补充 `productType`、`categorySection`、`publishStatus`，便于未切换到新票务接口的小程序页面识别快速通和草稿状态。

## 前端影响

- 小程序票务列表会看到后台已配置但未正式发布的商品，例如快速通草稿商品。
- 旧购票列表接口也会看到同一批票务商品，并返回 `productType/categorySection/publishStatus`，避免未切到 `/api/bff/tickets/products` 的小程序仍只显示老 3 条菜单或无法判断草稿状态。
- 前端应读取并展示 `publishStatus`，对 `draft`、`pendingReview` 商品禁用购买入口或展示待上线状态。
- 购买、报价仍以发布态为准，不能把草稿商品作为可售商品处理。
- 草稿和待审核商品的日历接口返回空分页，前端应展示待上线或暂无可售日期，不要进入页面级错误态。

## 鉴权和错误码

- 鉴权规则不变。
- `GET /api/bff/tickets/products` 和详情仍需要小程序登录 token。
- `POST /api/bff/tickets/quote` 对非 `published` 商品返回：
  - `code`: `BFF_TICKET_PRODUCT_NOT_ON_SALE`
  - `message`: `票务商品未发布，暂不可购买`

## 验证

- 本地已通过：`~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service -am compile`。
