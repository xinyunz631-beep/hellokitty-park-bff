# 管理后台商城中心原生接口

## 背景

管理后台前端已完成商城商品、分类、推荐、赠品、库存配送页面和领域类型收口，但原先仍调用裸 `/mall/**` mock 路径，后端缺少对应原生接口。本次在 `admin-config` 服务补齐 `/api/admin-config/mall/**`，并增加商城商品与票务商品的关联选择能力。

## 新增接口

| 模块 | 方法 | Path | 说明 |
| --- | --- | --- | --- |
| 商城商品 | GET | `/api/admin-config/mall/products` | 分页查询 SPU、SKU、规格、媒体、配送、售后和票务关联字段 |
| 商城商品 | GET | `/api/admin-config/mall/products/{id}` | 查询商品详情，`id` 支持 `spuId/productCode/dbId` |
| 商城商品 | POST | `/api/admin-config/mall/products` | 新增商城商品 |
| 商城商品 | PUT | `/api/admin-config/mall/products/{id}` | 编辑商城商品 |
| 商城商品 | PATCH | `/api/admin-config/mall/products/{id}/status` | 变更发布状态和售卖状态 |
| 商城分类 | GET/POST/PUT | `/api/admin-config/mall/categories/**` | 分类列表、新增、编辑 |
| 搜索推荐 | GET/POST/PUT | `/api/admin-config/mall/recommendations/**` | 推荐池和热搜词列表、新增、编辑 |
| 赠品规则 | GET/POST/PUT | `/api/admin-config/mall/gifts/**` | 赠品规则列表、新增、编辑 |
| 库存配送 | GET/PUT | `/api/admin-config/mall/inventory/**` | SKU 库存、价格、仓点、渠道和配送配置 |
| 票务选择 | GET | `/api/admin-config/mall/ticket-options` | 给商城套票、加购票、赠票选择器查询可关联票务商品 |

## 字段和行为

- 商城商品响应对齐前端 `MallProduct`，包含 SPU、SKU、规格组、图片、详情、售后、配送、发布生命周期和审计记录。
- 新增票务联动字段：
  - `ticketProductCodes`：关联票务商品编码数组。
  - `ticketBundleRules`：套票、加购票、赠票规则数组。
- 保存商城商品时，后端会校验所有关联票务商品编码必须存在且未删除。
- 商城配置阶段不扣减票务库存；真实下单扣减由后续订单服务处理。
- 库存列表以 SKU 为基础生成 `inventoryId=spuId_skuId`，编辑后会同步 SKU 快照和库存配送记录。

## 权限

新增菜单/按钮/API 权限：

- 菜单：`MALL`、`MALL_PRODUCT`、`MALL_CATEGORY`、`MALL_RECOMMENDATION`、`MALL_GIFT`、`MALL_INVENTORY`
- 按钮：`MALL_PRODUCT_CREATE`、`MALL_PRODUCT_EDIT`、`MALL_PRODUCT_STATUS`、`MALL_CATEGORY_EDIT`、`MALL_RECOMMENDATION_EDIT`、`MALL_GIFT_EDIT`、`MALL_INVENTORY_EDIT`
- API：`API_ADMIN_MALL_READ`、`API_ADMIN_MALL_CREATE`、`API_ADMIN_MALL_UPDATE`、`API_ADMIN_MALL_STATUS`

`SUPER_ADMIN` 默认拥有上述权限。

## 前端影响

- `hkp-admin/src/services/mall.ts` 需要从裸 `/mall/**` 切换为 `/admin-config/mall/**`。
- 可新增调用 `fetchMallTicketOptions` 获取票务选择器数据。
- 本地无真实后台登录态时，mock 会把 `/admin-config/mall/**` 映射回既有 `/mall/**` 领域 mock。

## 验证

- 本地后端：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
- UAT 已发布：服务器侧 Jenkins job shell fallback，分支 `uat`，模块 `admin-config,order,thirdparty`，构建号 `codex-admin-config-order-thirdparty-d16b3d4`。
- UAT 复验（2026-06-09）：`GET /api/admin-config/status` 返回 `200 OK/UP`；匿名 `GET /api/admin-config/mall/products?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- UAT 数据库复核：`admin_mall_product`、`admin_mall_sku`、`admin_mall_category`、`admin_mall_recommendation`、`admin_mall_gift_rule`、`admin_mall_inventory_record` 均已存在；商城菜单/API 权限已存在。
- UAT 登录态已验证：`GET /api/admin-config/mall/products?page=1&size=5`、`/mall/categories`、`/mall/recommendations`、`/mall/gifts`、`/mall/inventory` 均返回 `200 OK`，当前商城配置数据为空；`GET /api/admin-config/mall/ticket-options` 返回 `200 OK`，共 3 条票务选项。
- 登录态详情、保存、状态变更、库存编辑和不存在 `ticketProductCodes` 校验仍需前端联调或专用测试数据验证。
