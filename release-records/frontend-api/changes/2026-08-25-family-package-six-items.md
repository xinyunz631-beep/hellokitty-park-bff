# 2026-08-25 家庭套餐去掉设备速享卡只留 6 项

## 背景

运营结算表没有第④条设备速享卡。小程序套餐包含仍展示 7 项，需按现网口径删掉该赠品。

## 影响接口

| 方法 | 路径 | 鉴权 |
| --- | --- | --- |
| GET | `/api/bff/purchase/menus` | 登录 |
| GET | `/api/bff/purchase/menus/{menuNo}` | 登录 |
| GET | `/api/bff/tickets/products` | 登录 |
| GET | `/api/bff/tickets/products/{productCode}` | 登录 |
| GET | `/api/bff/tickets/packages/{productCode}` | 登录 |

`HKP-PKG-FAMILY-1088` 的 `packageItems[]` / `packageInfo.items[]` 从 7 条改为 6 条，不再返回 `PKG_ITEM_FAST_PASS_4`（80元速享卡（设备））。

已购旧单履约快照仍可能有这条，订单详情按当时购买内容展示，不要用新目录硬删旧单子项。

## 现网 6 项

1. 餐饮家庭套餐（城堡餐厅）
2. 指定日二日门票（2大1小）
3. 298元环球之旅亲子旅拍
4. 80元明星见面会（派对秀场），含合影券说明
5. 100元速享优惠卡（天使剧场）
6. 60元商品抵扣券（满300可用）

## 前端约束

1. 不要写死 7 项，按 `packageItems.length` 渲染。
2. 路径、方法、鉴权、入参不变。

## 发布

- 待发 UAT `admin-config`（目录变更，现网商品接口读库即可）
- 本轮不发 PROD
