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
- 当前分支头提交：`e246200 docs(release): 补充商城闭环补丁发布说明`
- 当前分支最新运行时代码：`06f71d5 feat(mall): 补齐商城内部读链路与售后评价能力`
- 该补丁运行时代码已进入 `origin/uat@6cca4bc`；`origin/uat` 最新文档头为 `bd8187b docs(frontend-api): 回填商城真实链路 UAT验证结果`
- 并行老分支 `origin/feature/mall-favorites-closure-20260620@6fb8218` 不是 `origin/uat` 祖先，只覆盖独立收藏特性，不包含本次内部只读链路、评价、物流、售后与去 mock 收口

## 当前 UAT 最终结果（2026-06-20 13:53 CST）

- `2026-06-20 13:26 CST` 时，商城主链路已恢复，唯一阻塞只剩收藏子链路 `GET/POST/DELETE /api/bff/mall/favorites* -> 500`。
- 继续向下排障时，已直接命中运行时根因：
  - UAT `member-service:8083` 的 OpenAPI 已包含 `/api/member/crm/favorites*`
  - 直连 `POST /api/member/crm/profile`、`POST /api/member/crm/addresses` 为 `200`
  - 直连 `POST /api/member/crm/favorites`、`/favorites/save`、`/favorites/delete` 全部 `500`
  - 进一步直查 UAT 数据库确认 `to_regclass('public.crm_member_favorite_product') = null`，收藏关系表缺失
- 本轮已按仓库事实源里的 `V44__create_crm_member_favorite_product.sql` 原样补到 UAT 数据库，没有改动任何业务 SQL 语义：
  - 补表前：`crm_member_favorite_product` 不存在
  - 补表后：表结构、注释和索引全部补齐
  - 用于排障的 `wx-debug / debug-user` 测试会员、收藏和统计数据已在验证后清理
- 补表后再次验证：
  - `GET /api/member/crm/favorites` -> `200`
  - `POST /api/member/crm/favorites/save` -> `200`
  - `POST /api/member/crm/favorites/delete` -> `200`
  - `GET /api/bff/mall/favorites` -> `200`
  - `POST /api/bff/mall/favorites` -> `200`
  - `DELETE /api/bff/mall/favorites/{productId}` -> `200`
- `2026-06-20 13:53 CST` 再次执行统一验收 `node scripts/accept-mall-closure.mjs`，结果已经闭环：
  - 后台商品 `total=100`
  - 内部只读商品 `total=100`
  - 小程序首页聚合 `categories=8/products=20/recommendations=1/gifts=1`
  - 小程序商品列表 `total=100`
  - 收藏、购物车、确认单主链路全部 `200`
  - `closure.closed = true`

## 前端验收口径

- 统一验收命令：`node scripts/accept-mall-closure.mjs`
- 当前验收脚本默认包含去 mock、收藏增删、购物车增删和确认单探针。
- 当前验收结论：静态去 mock 扫描通过，商城主链路探针已恢复，但收藏读写仍失败，所以商城仍未闭环。
- 因此当前不能再按“内部只读链路是否发布”来判定是否完成；要以收藏子链路 `500` 是否消失作为新的最后门槛。

## 本地验证

- `git diff --check`
- `node scripts/check-mall-real-data.mjs`
- `node scripts/probe-mall-closure.mjs`
- `node scripts/accept-mall-closure.mjs`

## 当前状态

- 商城运行态闭环已完成，最终验收以 `/tmp/hkitty-ticket-closure/accept-mall-closure-latest.json` 为准。
- 当前补丁分支与 UAT 运行态差异已进一步收敛为文档/提交流转，不再存在商城收藏 500 阻塞。
- 未在本机执行 Java 编译，因为当前环境没有 `mvn/mvnw`。
