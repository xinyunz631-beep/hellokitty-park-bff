# 小程序商城商品详情收藏状态回显

## 背景

小程序商品详情页调用收藏写接口后，后端只在 `POST/DELETE /api/bff/mall/favorites` 返回本次写入结果，`GET /api/bff/mall/products/{spuId}` 不返回当前登录用户对该商品的收藏状态。页面重新进入详情时无法知道该商品是否已收藏，只能显示默认未选中图标。

## 变更

- `GET /api/bff/mall/products/{spuId}` 响应补充 `favorited: boolean`。
- 字段按当前 BFF token 用户读取 member-service 收藏事实链路。
- 收藏事实链路不可用时，仅将 `favorited` 降级为 `false`，不影响商品详情主体读取。
- 小程序商品详情页读取 `favorited` 控制收藏图标选中态；收藏/取消收藏成功后立即同步当前页面状态。

## 前端影响

- `hkp-mp` 商品详情页可直接使用商品详情响应的 `favorited` 做初始回显。
- 收藏按钮点击后无需等待整页刷新即可切换选中态。
- 不新增接口路径；收藏新增/删除仍使用既有 `POST /api/bff/mall/favorites` 和 `DELETE /api/bff/mall/favorites/{productId}`。

## 验证

- `mvn -pl hellokitty-park-bff-service -am -Dtest=BffMallControllerTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过，覆盖商品详情 `favorited=true`。
- 小程序 `npm run typecheck`、`npm run check:package-boundary`、`npm run check:page-convention` 通过。
