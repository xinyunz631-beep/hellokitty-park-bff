# 商城首页三宫格广告和第三方库存同步命中修正

日期：2026-06-30

## 背景

商城首页配置层已有 `legacy_shop_home_banner` 和 `legacy_shop_home_secondary_ad` 资源位，但 `GET /api/bff/mall/home` 仍固定返回空 `banners`，小程序商城首页无法在推荐区上方展示三宫格 Banner。

当前 H5 导入商品保留旧商品号在 `linked_biz_id`，第三方库存同步只按 `product_code/spu_id/sku_id/barcode` 匹配，无法命中新导入的 H5 商品。

## 变更

- `GET /api/bff/mall/home` 新增读取小程序广告配置：
  - `banners` 返回 `legacy_shop_home_banner`。
  - `secondaryBanners` 返回 `legacy_shop_home_secondary_ad`。
  - 广告读取失败时只降级为空数组，不影响商城商品首页主体数据。
- 小程序商城首页读取 `secondaryBanners`，在分类区和“好物推荐”之间展示左大右双的三宫格图片 Banner。
- 小程序兼容广告里的旧 H5 跳转：
  - `#/productList?productCategoryId=...` 映射到商城商品列表分类页。
  - `#/productDetail?productId=...` 映射到商城商品详情页。
- 商品卡片展示现有 `salesText` 销售文案。
- 第三方库存同步新增按 `admin_mall_product.linked_biz_id` 匹配商品，并同步更新 `admin_mall_product.skus` 快照中的 `stock`，避免 SKU/库存表已变而商品详情仍显示旧库存。

## 销量说明

生产只读核对结果：

- 当前 124 个 H5 商品在 `admin_mall_product.skus`、`admin_mall_sku`、`admin_mall_inventory_record` 的 `soldStock/sold_stock` 均为 0。
- 历史商城订单明细存在，但记录的是门店/分类行，按商品 id、商品编码、旧商品号和商品名均无法可靠命中当前 H5 商品。

因此本轮不写销量 DML，不把门店/分类销量误灌到商品上；前端只展示已有 `salesText` 文案。

## 验证

- 本地 `BffMallControllerTest` 覆盖 `/api/bff/mall/home` 返回 `banners/secondaryBanners`。
- 本地 `hellokitty-park-xxl-job-service -am -DskipTests compile` 通过。
- 本地小程序 `npm run typecheck`、`npm run build:weapp` 通过。
- 已在生产 XXL-Job Admin 手动触发 jobId=3 一次，参数 `mall=getStorageCountInfo,storage=001041,hotel=disabled`，logId=909，结果 `handleCode=200`。
- 本次触发发生在新匹配逻辑发布前，执行日志显示 `mallFetched=100 mallMatched=0 mallUpdated=0 mallSkipped=100`，库存汇总未变化；发布 `xxl-job` 后需再触发一次验证命中数。

## 待发布

- 后端：`hellokitty-park-bff-service`
- 调度：`hellokitty-park-xxl-job-service`
- 小程序：`hkp-mp`
