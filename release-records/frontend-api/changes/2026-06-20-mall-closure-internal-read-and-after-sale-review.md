# 商城闭环补丁：内部只读链路、评价/售后/物流与去 mock 收口

日期：2026-06-20

## 影响范围

- 管理端内部只读商城链路：
  - `GET /api/admin-config/mini-program/mall/products`
  - `GET /api/admin-config/mini-program/mall/products/{id}`
  - `GET /api/admin-config/mini-program/mall/categories`
  - `GET /api/admin-config/mini-program/mall/categories/tree`
  - `GET /api/admin-config/mini-program/mall/recommendations`
  - `GET /api/admin-config/mini-program/mall/gifts`
- 小程序商城 BFF 读链路：
  - `GET /api/bff/mall/home`
  - `GET /api/bff/mall/categories`
  - `GET /api/bff/mall/products`
  - `GET /api/bff/mall/products/{spuId}`
  - `GET /api/bff/mall/recommendations`
  - `GET /api/bff/mall/gifts/available`
- 小程序商城评价：
  - `GET /api/bff/mall/reviews`
  - `GET /api/bff/mall/reviews/mine`
  - `GET /api/bff/orders/reviews/draft`
  - `POST /api/bff/orders/reviews`
- 小程序商城物流/售后：
  - `GET /api/bff/orders/{orderNo}/logistics`
  - `GET /api/bff/orders/{orderNo}/aftersales/types`
  - `GET /api/bff/orders/{orderNo}/aftersales/draft`
  - `POST /api/bff/orders/{orderNo}/aftersales`
  - `GET /api/bff/orders/aftersales`
  - `GET /api/bff/orders/{orderNo}/aftersales/progress`
- 管理端商城配置补口：
  - `PATCH /api/admin-config/mall/products/{id}/status`
  - `GET /api/admin-config/mall/delivery/options`
  - `GET /api/admin-config/mall/rule-conflicts`

## 变更内容

### 1. 管理端到小程序商城的读链路改成内部只读源

- `admin-config-service` 新增 `InternalMiniProgramMallController`。
- 新接口只返回：
  - 已发布
  - 已上架
  - 开放 `miniProgram` 渠道
  - 赠品还需满足真实时间窗
- `AdminConsoleSecurityProperties` 与 `application.yml` 已放行 `/api/admin-config/mini-program/mall/**`。
- `bff-service` 的 `AdminConfigClient`、`BffMallController`、`BffMallCartService`、`BffMallFavoriteService` 已改读这条内部只读链路，不再继续直连受保护的 `/api/admin-config/mall/**`。

### 2. 小程序商城评价、物流、售后首版真实接口补齐

- 评价：
  - 新增商品评价列表、我的评价、评价草稿、评价提交。
  - 提交和读取都不再把缺失评分补成默认 `5` 分。
- 物流：
  - 新增独立物流摘要与轨迹接口。
  - 页面不再依赖本地拼装物流信息。
- 售后：
  - 新增售后类型、草稿、提交、列表、进度接口。
  - 当前首版只覆盖退款型售后闭环，不宣称已包含退货退款、换货、补寄或凭证上传。

### 3. 商城相关假数据和联调脏值继续下沉收口

- 新增管理端与 BFF 两侧 `MallRuntimeSanitizer`。
- 已清理或阻断以下伪真实口径继续外露：
  - `UAT商城联调商品`
  - 精确 `默认规格`
  - `/mock-YYYYMMDD/` 图片路径
  - `Hello Kitty 官方商城`
  - `游客 / MBR-UNKNOWN`
- `BffMallController` 已移除 `safeSourceList()` 静默吞错逻辑，商城首页/分类/商品/推荐/赠品源接口失败时返回真实错误，不再伪装成空列表。

### 4. 管理端商城配置契约补口

- 商品状态变更支持 `reasonText` 审计持久化。
- 商品 `shippingRule.deliveryTemplateId/pickupPointIds` 纳入真实读写。
- 物流本轮只保留第三方配送模板候选，不开放自提点、自家物流、园区配送配置。
- 推荐位/赠品冲突查询支持 `scene/excludeId/sourceType/linkedProductIds/applicableProductIds/giftProductIds/publishStatus/startAt/endAt` 精确判冲。

## 前端影响

### hkp-mp

- 商城首页、分类、列表、详情的“200 但空列表”不再被视为正常结果；源接口失败时会收到真实错误。
- 商品详情评价区、评价列表页、订单“去评价”、物流页、售后页可以直接接真实 BFF。
- 纯虚拟或无需物流商品继续按真实“无需物流”下单，不回退成“不可配送”。

### hkp-admin

- 商城配置继续只面向第三方配送。
- 商品状态流可提交 `reasonText`。
- 推荐位/赠品冲突查询、第三方配送模板和内部只读商城链路都可以按真实字段继续联调。

## 发布前必须知道的事实

- 当前补丁分支：`origin/mall-closure-isolation-20260620`
- 当前头提交：`06f71d5 feat(mall): 补齐商城内部读链路与售后评价能力`
- 该分支已 rebase 到最新 `origin/uat@4079b21`
- 老分支 `origin/feature/mall-favorites-closure-20260620` 只覆盖收藏接口，不包含本次内部只读链路、评价、物流、售后与去 mock 收口

## 当前 UAT 真实阻塞

- 管理后台商品列表已有 `total=100` 已发布商品，但小程序商城列表仍 `total=0`
- 无鉴权访问 `GET /api/admin-config/mini-program/mall/products?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
- 带后台 token 访问同路径返回 `500 /api/admin-config/mini-program/mall/products failed`
- 小程序商品详情对后台真实样本 `SHENDA_11219009625` 仍返回 `500 /api/bff/mall/products/SHENDA_11219009625 failed`
- 后台真实商品样本仍回出：
  - `promotionText=UAT商城联调商品`
  - 精确 `默认规格`
  - `/mock-20260610/` 图片资源

## 前端验收口径

- 统一验收命令：`node scripts/accept-mall-closure.mjs`
- 当前验收结论：静态去 mock 扫描通过，但 UAT 真链路探针失败，商城未闭环。
- 因此发布这条补丁时，不能只看 `origin/uat` 是否有新提交；必须确认这条分支对应代码已真正部署，并且真实商品样本已完成清洗。

## 本地验证

- `git diff --check`
- `node scripts/check-mall-real-data.mjs`
- `node scripts/probe-mall-closure.mjs`
- `node scripts/accept-mall-closure.mjs`

## 当前状态

- 已提交分支，待合入/发布。
- 未在本机执行 Java 编译，因为当前环境没有 `mvn/mvnw`。
