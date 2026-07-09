# 商城首页按 H5 销量 Top6 展示

## 背景

- H5 商城列表 `searchProduct` 返回的 `quantity` 是当前页面用于展示“人付款”的销量口径。
- 小程序首页此前由前端从 `/api/bff/mall/home.products` 再过滤熊本熊素材，导致后端有 6 个有效推荐商品时前端只剩 1 个。
- 商城库存仍由深大库存同步任务每天 00:30 更新，前端读取的是本地 `admin_mall_inventory_record/admin_mall_sku/admin_mall_product.skus` 库存快照。

## 变化

- `admin_mall_product` 新增 `sales_count`，用于保存 H5 商城销量。
- `shendaMallInventorySyncJobHandler` 保持原深大库存同步，同时在生产配置默认开启 H5 销量同步：
  - 调 H5 `POST /mobileapi/control/searchProduct`
  - 用 `productId/parentProductId` 匹配本地 `product_code/linked_biz_id/spu_id`
  - 将 `quantity` 写入 `admin_mall_product.sales_count`
- `/api/bff/mall/home` 的 `products` 改为后端按 `salesCount DESC` 返回 6 个有效商品。
- 商品响应新增 `salesCount`；小程序商品卡片优先显示 `已售X`，没有销量时继续显示原 `salesText`。
- 小程序首页移除本地熊本熊过滤和本地推荐裁剪，直接展示后端返回的 `products`。

## 验证

- `mvn -q -pl hellokitty-park-xxl-job-service -am -Dtest=ShendaMallInventorySyncServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-order-service,hellokitty-park-bff-service,hellokitty-park-xxl-job-service -am -DskipTests -Dcode.quality.skip=true compile`
- `npm run typecheck`
- `npm run build:weapp`

## 发布

- 后端待发布：`admin-config`、`order`、`bff`、`xxl-job`
- 前端待上传：`hkp-mp`
- 发布后手动触发 `/api/xxl-job/shenda/mall-inventory/sync`，确认返回 `h5SalesSource=h5-searchProduct` 且 `h5SalesMatchedCount` 大于 0。
