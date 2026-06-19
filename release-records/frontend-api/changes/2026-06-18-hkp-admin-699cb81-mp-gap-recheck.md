# hkp-admin 699cb81 / hkp-mp 7155b19 小程序 BFF gap 复核

## 背景

- 复核时间：2026-06-18 14:34 CST
- 前端契约基线：
  - `hkp-admin@699cb81 docs(coupon): 修正小程序券链路签名口径`
  - `hkp-mp@7155b19 fix(mall): 适配商城空态购物车响应`
  - 复核追加到最新前端文档提交：`hkp-admin@1d4ddc8 同步票务出票与核销回调验收证据`、`hkp-mp@a2bb7ed 补充票务出票与核销回调验收证据`
  - 再次校准到当前前端 HEAD：`hkp-admin@ea96765 同步门票真实微信支付契约`、`hkp-mp@320f860 适配门票真实微信支付链路`
- 后端基线：
  - `/Users/zhangxinyun/Documents/HelloKitty乐园后端项目`
  - `origin/uat@2e44302 fix(pay): 接入微信真实退款`
- 本次只做 gap 复核，不改前端仓库；前端可读结果统一沉淀在后端 `release-records/frontend-api/`。

## 比对范围

1. `hkp-admin/docs/codex/admin-api-requirements/mp-bff-requirements/*.md`
2. `hkp-mp/src/core/services/bff-*.ts`、`src/core/request/index.ts`
3. `hellokitty-park-bff-service` 当前 Controller、签名安全配置和既有 `release-records/frontend-api` 记录

## 复核结论

### 1. 当前没有新增的后端 BFF 路由缺口

前端本轮要求的小程序真实接口，在后端 `origin/uat` 当前源码中都已存在：

| 领域 | 前端接口 | 后端证据 |
| --- | --- | --- |
| 优惠券/K 币 | `GET /api/bff/member/coupons`、`GET /api/bff/member/coupon-packages`、`POST /api/bff/member/kcoin/exchanges` | `BffMemberCouponController`、`BffMemberKcoinController` |
| 促销 | `POST /api/bff/promotion/quote`、`POST /api/bff/promotion/lock|confirm|release`、`POST /api/bff/promotion/coupons/claim|refund-return`、`GET /api/bff/promotion/coupons/available` | `BffPromotionController` |
| 订单 | `POST /api/bff/orders/confirm`、`POST /api/bff/orders`、`POST /api/bff/orders/{orderNo}/pay`、`POST /api/bff/orders/{orderNo}/refunds`、`GET /api/bff/orders/{orderNo}`、`GET /api/bff/orders/{orderNo}/detail` | `BffOrderController` |
| 商城 | `GET /api/bff/mall/home|categories|products|products/{spuId}|recommendations|gifts/available`、`GET /api/bff/mall/cart|count`、`POST/PATCH/DELETE /api/bff/mall/cart/items/**` | `BffMallController`、`BffMallCartController` |
| CRM 入口 | `GET /api/bff/crm/entries/coupons|exchanges|items/{itemNo}` | `BffCrmEntryController` |

`6ecc3be..2e44302` 之间的新提交只触达：

- `hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/controller/order/BffOrderController.java`
- `hellokitty-park-order-service/src/main/java/com/example/hellokitty/order/controller/OrderThirdPartyController.java`
- `hellokitty-park-order-service/src/main/java/com/example/hellokitty/order/service/UnifiedOrderService.java`
- `hellokitty-park-pay-service/src/main/java/com/example/hellokitty/pay/provider/AlipayPaymentProvider.java`
- `hellokitty-park-pay-service/src/main/java/com/example/hellokitty/pay/provider/ChannelRefundResult.java`
- `hellokitty-park-pay-service/src/main/java/com/example/hellokitty/pay/provider/PaymentProvider.java`
- `hellokitty-park-pay-service/src/main/java/com/example/hellokitty/pay/provider/WechatPaymentProvider.java`
- `hellokitty-park-pay-service/src/main/java/com/example/hellokitty/pay/service/PayService.java`
- `release-records/frontend-api/api-change-log.md`
- `release-records/frontend-api/changes/2026-06-18-ticket-order-real-wechat-pay.md`
- `release-records/frontend-api/changes/2026-06-18-ticket-zhiyoubao-img-code-image.md`
- `release-records/frontend-api/mini-program-api.md`

这段变更里虽然触到了 `BffOrderController`，但只是把门票订单从旧 `paymentSkipped/BYPASS_` 直出票契约切回真实微信支付，不包含新的小程序 BFF 路由增删，也没有改坏小程序签名边界。

补充：按 `hkp-mp` 源码实抽的请求层结果，当前共有 68 组 `METHOD + /api/bff/**` 调用。与后端 `hellokitty-park-bff-service` Controller 方法级比对后，唯一“未命中”项是 `${getRuntimeConfig().apiHost}/api/bff/files/images` 这条图片 URL 拼接常量，它不是 HTTP 请求定义，不构成后端接口缺口。

2026-06-18 随后前端先刷新到 `hkp-admin@1d4ddc8` 与 `hkp-mp@a2bb7ed`。这两次提交只改 `docs/codex/**` 验收文档，集中回填票务 `WAIT_USE -> USED/FULFILLED` 闭环证据，没有新增 service、request、page 运行时代码，也没有新增后端接口路径要求。

同日最新前端 HEAD 又推进到 `hkp-admin@ea96765` 与 `hkp-mp@320f860`。其中：

- `hkp-admin@ea96765` 仍然只改 `docs/codex/**`，没有新增运行时代码。
- `hkp-mp@320f860` 改了 `src/core/services/bff-order-api.ts`、`src/pkg-ticket/pages/checkout/index.tsx`、`src/pkg-ticket/services/order-draft.ts`，但变更只收口到已登记的“门票恢复真实微信支付”契约：前端移除了 `prepay.paymentSkipped` 运行时依赖，门票创建订单后必须继续调用 `POST /api/bff/orders/{orderNo}/pay` 并消费真实 `paymentParams/payParams`。这不是新的后端路径缺口，而是已记录支付链路恢复后的前端跟进。

再按 `7155b19..320f860` 实抽，当前真正的运行时代码增量也只剩这 3 个文件，且都围绕同一件事：

- `src/core/services/bff-order-api.ts`：从 `BffOrderPrepay` 类型里删除 `paymentSkipped?: boolean`
- `src/pkg-ticket/pages/checkout/index.tsx`：删除“`paymentSkipped` 即视作出票成功”的前端快捷分支
- `src/pkg-ticket/services/order-draft.ts`：删除“创建单即出票则直接返回成功”的旧兼容逻辑，门票创建单后统一继续调用 `payBffOrder(orderNo, 'WECHAT')`

所以这段最新小程序运行时代码变化，已经可以更准确地定性成：

- 不是新增后端接口
- 不是新增字段要求
- 而是前端把旧 `paymentSkipped/BYPASS_` 兼容分支彻底删干净，完全收口到当前后端已经恢复的真实 `/api/bff/orders/{orderNo}/pay + paymentParams` 契约

所以按当前前后端 HEAD 复核，本轮真正被最新提交上推的剩余票务 gap，已经从“旧免支付分支兼容”收口到两件事：

1. 微信开发工具里的真实支付成功后出票复验。
2. 后台票码实例和核销流水一致性证据。

### 2. 前后端签名口径一致

当前口径是：

- `POST /api/bff/promotion/quote|lock|confirm|release`
- `POST /api/bff/promotion/coupons/claim|refund-return`
- `POST /api/bff/member/kcoin/exchanges`
- `POST/PATCH/DELETE /api/bff/mall/cart/items/**`

这些高风险写接口继续 `登录+签名`。

统一订单相关接口继续 `Bearer-only`，不强制 HMAC：

- `POST /api/bff/orders/confirm`
- `POST /api/bff/orders`
- `POST /api/bff/orders/{orderNo}/pay`

前端代码、前端契约文档和后端签名排除名单三者一致，不存在这轮新增的签名 gap。

### 3. 本轮发现的是前端摘要文档遗漏，不是后端缺口

`hkp-mp` 当前源码已经在调用下列接口：

- `POST /api/bff/promotion/quote`
- `GET /api/bff/mall/products/{spuId}`
- `GET /api/bff/orders/{orderNo}/detail`

后端源码和 `release-records/frontend-api` 也都已经记录这些路径。但 `hkp-admin/docs/codex/admin-api-requirements/mp-bff-requirements/route-api-map.md` 作为摘要表，没有把这三项单独列全。

这属于前端摘要文档不完整，不应误判为后端缺路由。

### 4. 仍有一批页面能力不是后端 BFF 缺路由，而是前端仍在 mock 或本地态

这部分能力如果继续对外宣称“全量真实接口闭环”，结论会失真。它们不是这轮 BFF Controller 缺口，但仍是当前版本的真实 gap：

| 领域 | 现状 | 源码证据 | 后端状态 |
| --- | --- | --- | --- |
| 餐饮 | `index`、`merchant-detail`、`checkout` 当前都是 `BaseEmpty`“准备中”占位；其中 `merchant-detail`、`checkout` service 仍直接 `resolveMockData(...)` | `pkg-dining/pages/index/index.tsx`、`pkg-dining/pages/merchant-detail/index.tsx`、`pkg-dining/pages/checkout/index.tsx`、`pkg-dining/services/merchant-detail.ts`、`pkg-dining/services/checkout.ts` | 当前小程序 BFF 未提供餐饮对应真实接口 |
| 门票园区导览 | `park-guide` 仍直接 `resolveMockData(...)` | `pkg-ticket/services/park-guide.ts` | 当前小程序 BFF 无独立园区导览接口记录 |
| 订单售后/物流/评价 | 售后列表、售后进度、售后申请、售后类型、物流、评价列表、评价创建全部仍直接 `resolveMockData(...)` | `pkg-order/services/aftersale-*.ts`、`logistics.ts`、`review-*.ts` | 后端只有管理端 `/api/admin-config/orders/aftersales|logistics|reviews`，没有对应小程序 BFF 路由 |
| 会员成长值 | `member-growth` 仍直接 `resolveMockData(...)` | `pkg-member/services/member-growth.ts` | 当前小程序 BFF 无成长值专用接口；现有 BFF 仅在会员资料里返回聚合字段如 `growthValue` |
| 商城收藏 | 收藏页仍只读本地收藏 | `pkg-mall/services/favorites.ts` 注释明确“后端未提供收藏 BFF 前只展示本地收藏” | 当前小程序 BFF 无收藏接口 |
| 商城搜索 | 商品搜索结果和“相关商品”已经走真实 `GET /api/bff/mall/products`；前端本地只剩 `hotKeywords` 和搜索历史 | `pkg-mall/services/search.ts`、`pkg-mall/pages/search/index.tsx`、`pkg-mall/pages/products/index.tsx` | 后端当前没有独立搜索热词/联想词/历史同步接口；这不是当前商品搜索结果链路的缺口 |
| 微信支付 | 无真实支付参数时会弹原生确认框完成“本地闭环” | `core/utils/wechat-actions.ts` 注释明确“无真实支付参数时用原生确认弹窗完成本地闭环” | 若订单未返回真实 `paymentParams`，前端仍可能出现假支付成功体验；这属于支付联调/配置 gap，不是 BFF 路由缺口 |

按责任类型再拆分如下：

#### A. 后端当前缺少小程序 BFF 专用接口

- 餐饮详情、餐饮结算
- 门票园区导览
- 小程序售后/物流/评价
- 小程序成长值专用页
- 商城收藏

这类能力后端当前只有管理端接口、聚合字段，或完全没有对应 BFF 路由，后续需要军令部补接口或明确下线页面。

业务补充口径：

- 分享收益/提现属于分销模块，本轮不需要对接，后续 gap 和派单范围按排除项处理。

#### B. 后端已有核心路由，但前端仍保留本地兜底或假闭环

- 商城搜索：商品结果已经走 `GET /api/bff/mall/products`，但热词/联想/历史仍是前端本地逻辑
- 微信支付：商城/酒店/票务下单已能调用真实 `orders/create/pay`，但 `paymentParams` 缺失时仍会走本地确认弹窗
- 售后上下文：订单详情已走真实 `GET /api/bff/orders/{orderNo}`，但 `pkg-order/services/aftersale-context.ts` 仍优先读 `local-order`，未命中再回静态 `mock-data`

这类能力优先级不在“补路由”，而在“前端去本地闭环”和“支付/售后链路联调”。

#### C. 纯客户端临时状态，不单独算后端接口缺口

- 门票草稿 `pkg-ticket/services/order-draft.ts`
- 酒店草稿 `pkg-hotel/services/order-draft.ts`
- 商城搜索历史 `pkg-mall/services/search.ts`

### 5. 可直接派单的页面级 gap 表

| 优先级 | 页面/服务 | 当前页面状态 | 当前数据来源 | 最小能力面 | 责任判断 |
| --- | --- | --- | --- | --- | --- |
| P0 | `pkg-order/pages/aftersale-list`、`aftersale-type`、`aftersale-apply`、`aftersale-progress` | 完整页面 | `pkg-order/services/aftersale-*.ts` 全部 `resolveMockData(...)`，且售后上下文优先读 `local-order` | 当前用户售后列表、售后可选类型、售后申请提交、售后进度详情 | 军令部后端需要补小程序 BFF；当前只有管理端 `/api/admin-config/orders/aftersales/**` 不够 |
| P0 | `pkg-order/pages/review-list`、`review-create` | 完整页面，但身份参数未接好 | `pkg-order/services/review-*.ts` 全部 `resolveMockData(...)` | `review-list` 需要商品评价列表；`review-create` 需要待评价订单元数据、评价提交、图片上传后的评价关联 | 军令部后端需要补小程序 BFF，但前端也要先补路由参数：`review-list` 当前没带 `spuId/itemId`，`review-create` 当前没带 `orderId/itemId` |
| P0 | `pkg-order/pages/logistics` | 完整页面 | `pkg-order/services/logistics.ts` 直接 `resolveMockData(...)`，且当前 service 不接 `orderId` | 当前用户物流详情、轨迹、确认收货 | 军令部后端需要补小程序 BFF；管理端物流接口不是小程序读模型。若要保留“确认收货”按钮，还需要补 member 侧状态流转接口 |
| P1 | `pkg-member/pages/member-growth`、`member-growth-detail` | 完整页面 | `pkg-member/services/member-growth.ts` 直接 `resolveMockData(...)` | 成长值摘要、等级列表、等级说明、成长值流水 | 军令部后端需要补小程序 BFF；但现有 `/api/bff/crm/profile` + `/api/bff/crm/center` 已能复用基础资料、当前成长值和等级列表，真正缺的是成长值规则文案和流水 |
| P1 | `pkg-mall/pages/favorites` | 完整页面 | `pkg-mall/services/favorites.ts` 只读本地收藏 | 收藏列表、失效状态、增删收藏、跨设备同步策略 | 先要业务定口径；若要求登录态同步，军令部补 BFF；若接受本地收藏，应从“全量去 mock”范围排除 |
| P2 | `pkg-ticket/pages/park-guide` | 完整页面但内容极轻 | `pkg-ticket/services/park-guide.ts` 直接 `resolveMockData(...)` | 导览标题、大图、服务分区 | 可由军令部补极简 BFF，也可改走 CMS/内容配置；优先级低于交易链路 |
| P2 | `pkg-dining/pages/index`、`merchant-detail`、`checkout` | `index/merchant-detail/checkout` 三页都还是 `BaseEmpty`“准备中”占位页 | 页面空态 + `pkg-dining/services/merchant-detail.ts`、`checkout.ts` mock 占位 | 若未来开放，需要餐饮首页/商家详情/确认单/下单 | 当前更像产品未开域，不建议按 P0 派后端实现 |
| 排除项 | `pkg-member/pages/share*`、`withdraw*` | 分销模块，业务已明确本轮忽略 | 页面空态 + `pkg-member/services/share*.ts|withdraw*.ts` mock 占位 | 本轮不派后端、不纳入 gap 收口 | 若未来重开，再单独按分销域评估 | 不纳入本轮 |
| P0 | `core/utils/wechat-actions.ts` 被票务/酒店/商城下单复用 | 真交易页共享能力 | 无真实 `paymentParams` 时弹本地确认框 | 真实微信支付参数、真实取消/失败回调处理 | 不是 BFF 路由缺口；属于支付配置/联调缺口，需要军令部 + 支付配置一起收口 |

这类本地缓存用于跨页面草稿恢复或用户历史记录，本身不是 mock 接口，也不应被当成后端 API 缺口；但不能再拿它们掩盖真实接口失败。

### 6. 派单前要先补齐的前端身份参数 gap

这几项如果不先补，后端就算把接口做出来，页面也拿不到正确业务对象：

- `pkg-order/pages/index/index.tsx` 里 `shouldPassOrderId()` 没把 `去评价` 算进去，导致 `orderReviewCreate` 当前拿不到 `orderId`。
- `pkg-mall/pages/product-detail/index.tsx` 跳 `orderReviewList` 时没有带 `spuId`/`itemId`，当前无法定义真实商品评价列表接口该查哪一个商品。
- `pkg-order/pages/aftersale-list/index.tsx` 跳 `orderAftersaleProgress` 时没带 `serviceNo` 或 `orderId`，售后进度页当前只能继续吃 mock。
- `pkg-order/services/logistics.ts` 当前没有任何入参，虽然订单列表页跳物流时会带 `orderId`，但 service 层没有接。

结论：售后进度、物流、评价这三条除了后端 BFF 缺口，还各自带一个前端“对象标识没传到页面”的问题，派单时要一并拆给前端。

### 7. 建议最小 BFF 接口面

下面不是“理想大而全接口”，而是按当前页面最小闭环需要收口的接口面。

#### 7.1 售后

- `GET /api/bff/orders/aftersales?page=1&size=20&status=processing|completed`
  - 返回售后列表页 `tabs + records`
  - 数据可复用 `park_order`、`admin_order_aftersale`
- `GET /api/bff/orders/{orderNo}/aftersale-options`
  - 返回售后类型页 `order + tipText + types`
  - 规则可先按订单状态和金额推导，不要求前端本地再算
- `POST /api/bff/orders/{orderNo}/aftersales`
  - 提交 `type/reason/remark/proofImages/contact`
  - 返回 `aftersaleNo/serviceNo/status`
- `GET /api/bff/orders/aftersales/{aftersaleNo}`
  - 返回进度页 `status + refundAmount + reason + fields + progress`
  - 可直接复用 `admin_order_aftersale.payload.progress` 和订单统一时间线

#### 7.2 评价

- `GET /api/bff/mall/products/{spuId}/reviews?page=1&size=20`
  - 对应商品详情“查看更多评价”
  - 返回 `filters + reviews`
- `GET /api/bff/orders/{orderNo}/review-meta`
  - 对应订单“去评价”页
  - 返回 `productImageSrc/productTitle/tags/defaultTagKey/maxLength`
- `POST /api/bff/orders/{orderNo}/reviews`
  - 提交 `itemId/tagKey/content/images/anonymous`

补充约束：

- 当前前端还没把 `spuId/itemId/orderNo` 传完整，所以评价接口应和前端路由参数补齐一起派。
- 管理端 `/api/admin-config/orders/reviews/**` 适合审核，不适合直接拿来给小程序做商品评价页或用户提交页。

#### 7.3 物流

- `GET /api/bff/orders/{orderNo}/logistics`
  - 返回 `productImageSrc/statusText/companyText/trackingNumberText/hotlineText/quantityText/totalAmountText/traces`
  - 数据可复用 `park_order` + `admin_order_logistics`
- `POST /api/bff/orders/{orderNo}/confirm-receive`
  - 只有在 order-service 增加 member 侧“确认收货 -> 待评价”状态流转后才应开放
  - 若短期不补该状态流转，前端应先隐藏或置灰“确认收货”按钮，不应继续保留本地成功态

当前源码检索未发现现成的小程序 member 侧“确认收货”接口，不能直接把管理端物流更新接口拿来给会员自己调用。

#### 7.4 成长值

现有能力并不是零：

- `/api/bff/crm/profile` 已有 `growthValue/nextLevelCode/nextLevelName/nextLevelGrowth`
- `/api/bff/crm/center` 已有 `levels`
- `member-service` 已在读 `crm_member_level_rule`、`crm_member_benefit`、`admin_member_growth_record`
- 前端 `pkg-member/pages/member-growth/index` 真实在吃 `backgroundImageSrc/avatarImageSrc/member/levels/levelRuleIntro`
- 前端 `pkg-member/pages/member-growth-detail/index` 真实在吃 `growthRuleSections/growthRecords`
- 当前 `profile/center` 只能覆盖 `avatar + growthValue + levels` 这层基础资料，`levelRuleIntro/growthRuleSections/growthRecords` 仍没有小程序专用出口

因此最小补口建议是：

- 继续复用 `GET /api/bff/crm/profile`
- 继续复用 `GET /api/bff/crm/center`
- 新增 `GET /api/bff/crm/growth`
  - 补 `backgroundImageSrc/avatarImageSrc/levelRuleIntro/growthRuleSections`
- 新增 `GET /api/bff/crm/growth/records?page=1&size=20`
  - 补 `growthRecords`

如果为了尽快闭环，也可以先把 `growth` 做成聚合接口，一次返回当前前端 `MemberGrowthData` 整体结构；等后面需要分页再拆 `records`。

#### 7.5 收藏

当前代码边界已经比较明确：

- 收藏页 `pkg-mall/pages/favorites/index` 自身要求登录
- 商品详情点收藏时也会先 `ensureLogin('登录后可收藏商品')`
- 但实际写入的仍只是本地 `MINI_STORAGE_KEYS.mallFavorites`
- 后端现有能力只有 `crm_member_stat.favorite_count` 摘要，经 `CrmMemberProfileView/BffCrmMemberProfileView.favoriteCount` 透出
- 当前仓库里没有收藏明细表、收藏列表接口、增删收藏接口，也没有把本地收藏动作回写 `favorite_count` 的链路

这意味着当前“收藏”不是未接完的真实 BFF，而是“登录态约束下的本地收藏”：

- 如果业务确认要跨设备同步，最小接口面建议：

- `GET /api/bff/mall/favorites`
- `POST /api/bff/mall/favorites`
- `DELETE /api/bff/mall/favorites/{spuId}`

- 如果业务接受纯本地收藏，那收藏就不该继续算在“全量去 mock”里。
- 如果业务要求会员中心 `favoriteCount` 和收藏页联动，那也不能继续只靠本地缓存，需要把摘要和明细统一到同一后端源。

#### 7.6 园区导览

当前前端页面实际只消费 3 个字段：

- `title`
- `imageSrc`
- `sections[]`

并且 `pkg-ticket/pages/park-guide/index` 当前没有 `loginRequired`，也就是默认按公开页渲染。

现有后端/BFF 能力也不是零：

- `BffCmsController.resources(...)` 和 `BffPurchaseController.resources(...)` 都能读 `adminConfigClient.activeCmsResources(...)`
- `AdminLegacyPlatformController` 已把 `parkGuide` 纳入兼容内容类型
- `CmsResourceSlotView` 现有字段是 `slotName/imageUrl/mobileImageUrl/linkType/linkTarget/...` 这类资源位模型，不是页面直接要的 `title/imageSrc/sections[]`
- 当前 BFF `publicPaths` 里没有 `/api/bff/cms/resources` 或 `/api/bff/purchase/resources`，直接复用还会把现在的公开导览页变成登录态接口

因此园区导览当前真正缺的不是底层内容源，而是：

- 一层把 CMS 资源位整理成 `title/imageSrc/sections[]` 的薄适配
- 以及“园区导览是否保持公开可读”的认证决策

如果延续当前前端行为，最薄实现更像是：

- 新增公开的 `GET /api/bff/tickets/park-guide` 或等价适配接口
- 底层继续复用 CMS/兼容内容配置，不新建业务表

### 8. 后端可复用能力和建议归属

这一段的目的不是再抽象提方案，而是明确后端哪些能力已经存在，后续不要从零重造。

| 领域 | 当前可复用后端能力 | 证据判断 | 建议归属 |
| --- | --- | --- | --- |
| 售后 | 管理端已经有 `admin_order_aftersale` 读写、`toAftersale(...)` 视图整理，以及订单统一时间线聚合 | 说明售后列表、进度、审核流转已有后台数据源；当前缺的是小程序自己的读模型和提交流程 | `bff-service` 新增小程序路由；底层优先复用 `admin-config` 现有售后扩展表或补一个 order/member 侧 service，而不是另起一套新表 |
| 物流 | 管理端已经有 `admin_order_logistics` 读写、`toLogistics(...)` 视图整理 | 说明物流详情和轨迹有现成扩展表可复用；但当前没找到 member 侧“确认收货”状态流转 | 先补 `GET /api/bff/orders/{orderNo}/logistics`；`confirm-receive` 需要 `order-service` 先补用户态状态流转，再由 BFF 暴露 |
| 评价 | 管理端已经有 `admin_order_review` 读写、`toReview(...)` 视图整理 | 说明后台审核视图已有；但它更像审核后台，不是商品评价列表，也不是会员自己提交评价的读写模型 | 商品评价列表更适合落商城/订单聚合；会员提交评价建议落 `order-service` 或对应商品域，再由 BFF 编排 |
| 成长值 | `member-service` 已有 `findActiveLevels()`、`findActiveBenefits()`，且直接读 `admin_member_growth_record` | 说明等级、权益、成长值流水都有现成数据源；当前只是 BFF 没把成长值页真正需要的结构吐出来 | 优先落 `member-service` 新方法，再由 `bff/crm` 聚合；不建议绕到 `admin-config` 给小程序直接提供成长值 |
| 收藏 | 当前只有 BFF profile 聚合字段里的 `favoriteCount`，没有收藏明细或写接口 | 说明后端现在只有摘要，没有收藏明细源 | 先要业务确认是否真的要登录态同步；确认后再决定落商城域还是会员域 |

进一步拆到开发派单，建议按下面归属：

- 军令部后端：
  - 售后、物流、评价、成长值的小程序 BFF 能力面
  - 物流确认收货所需的 member 侧状态流转
  - 若业务确认要跨设备同步，再补商城收藏
- 前端攻城狮：
  - 把 `orderId/spuId/itemId/aftersaleNo` 这些对象标识从路由一路传到 service
  - 去掉无真实 `paymentParams` 时的本地支付成功假闭环
  - 物流、售后进度、评价页接入后端返回对象，不再本地拼接
- 产品/业务：
  - 明确收藏是否要跨设备同步
  - 明确餐饮、分享、提现是否进入本轮“全量去 mock”范围

### 8.1 不是从零做的几件事

这一段的目的是避免后续派单时把“补一层 BFF 聚合”误说成“整条链路从零做”。

#### 1. 售后申请不能直接拿现有退款接口顶上

后端当前已有：

- `POST /api/bff/orders/{orderNo}/refunds`

但它底层只接：

- `refundAmountCent`
- `lineNos`
- `reason`

当前前端 `pkg-order/pages/aftersale-apply/index.tsx` 实际页面却还要处理：

- `selectedTypeText`
- `remarkText`
- `proofImages`
- `contactName/contactMobile`

而且提交成功后还会跳进一个独立的售后进度页。因此：

- 现有退款接口最多只能复用“退款动作”的一部分能力，
- 不能直接闭环 `aftersale-type`、`aftersale-apply`、`aftersale-progress` 这一整套页面，
- 仍然需要单独的小程序售后读写模型。

#### 2. 评价图片上传基础设施已经有，不该再重复造

当前后端已经有：

- `POST /api/bff/files/images`

所以 `review-create` 真正缺的不是“上传图片能力”，而是：

- `GET /api/bff/orders/{orderNo}/review-meta`
- `POST /api/bff/orders/{orderNo}/reviews`
- `GET /api/bff/mall/products/{spuId}/reviews`

再加上前端自己要先把：

- `orderNo/itemId`
- `spuId/itemId`

这两组对象标识从路由传到 service。图片上传本身不需要再单独补一套接口。

#### 3. 成长值页缺的是页面聚合，不是底层数据表

当前已有能力：

- `/api/bff/crm/profile` 已有当前会员 `growthValue` 和下一等级提示字段
- `/api/bff/crm/center` 已有 `levels`
- `member-service` 已直接读取 `crm_member_level_rule`
- `member-service` 已直接读取 `admin_member_growth_record`

因此成长值页不是“无数据可读”，而是：

- 前端页面需要的 `levelRuleIntro/growthRuleSections/backgroundImageSrc`
- 以及单独的 `growthRecords`

还没有被 BFF 按页面结构吐出来。它更像 BFF 聚合出口缺失，而不是成员域没有底层能力。

#### 4. 物流和售后进度现在连对象标识都不稳定

这不是后端单边补接口就能收口的问题。

当前前端源码现状是：

- `pkg-order/services/logistics.ts` 没有任何入参
- `pkg-order/pages/logistics/index.tsx` 初始化时也没读路由参数
- `pkg-order/services/aftersale-progress.ts` 只有 `orderId/typeText/reasonText`，`serviceNo` 还是用 `orderId` 本地拼出来的
- `pkg-order/pages/aftersale-list/index.tsx` 跳进进度页时没有显式传 `serviceNo`

所以物流和售后进度后续即使补了 BFF 详情接口，前端也必须先把：

- `orderNo`
- `aftersaleNo/serviceNo`
- 需要的话还有 `logisticsId`

这些对象标识真正传下来，页面才能稳定命中真实记录。

### 8.2 剩余页面的边界再收一层

这部分主要解决一个问题：不要把所有“还在 mock 的页”都打成同一种 backend gap。

#### 1. 园区导览不是全新业务域，但当前也不能直接复用现有 BFF

`pkg-ticket/pages/park-guide/index.tsx` 当前页面只吃 3 类字段：

- `title`
- `imageSrc`
- `sections[]`

后端现状是：

- 管理端兼容内容中心已经有 `parkGuide` 资源类型
- BFF 已有 `/api/bff/cms/resources`、`/api/bff/purchase/resources`
- 但现有 `CmsResourceSlotView` 只有 `slotCode/slotName/imageUrl/linkType/linkTarget/description`
- 而且当前 BFF `publicPaths` 里并没有放开 `/api/bff/cms/**` 或 `/api/bff/purchase/**`

所以：

- 园区导览不需要新建复杂业务域或交易表，
- 但也不能说“现有 BFF 直接可用”。

更准确的判断是：

- 最省成本做法是基于现有 `parkGuide` 内容配置或 CMS 资源，补一层极薄的导览适配接口；
- 同时必须补一个认证决策：要么导览改成登录页，要么把对应读取接口放进公开路径。

#### 2. 收藏如果要跨设备同步，当前是真正的新后端能力

当前后端能证明存在的只有：

- `/api/bff/crm/profile` 里的 `favoriteCount`

但没有发现：

- 收藏明细表读模型
- 收藏增删写接口
- 会员侧收藏列表接口

所以收藏和成长值不一样，它不是“底层有数据，BFF 还没吐出来”，而是：

- 如果要跨设备同步，就是真正的新后端能力；
- 如果业务接受本地收藏，它就不该继续算在 backend gap 里。

#### 3. 商城搜索真正已接入的是商品结果，不是热词和历史

当前前端源码已经明确：

- `fetchMallSearchRelatedProducts(keyword)` 直接调用 `fetchBffMallProducts({ keyword, page: 1, size: 6 })`
- 搜索页“相关商品”直接吃真实商品接口返回
- 搜索结果页也是商城商品真实查询链路
- 本地保留的是 `hotKeywords`
- 本地保留的是 `history`

因此搜索这条线不能再笼统写成“仍是 mock”。

更准确的说法是：

- 商品搜索结果本身已经是后端真实链路；
- 如果业务未来要求服务端统一热词、联想词、跨设备历史搜索，再补专门接口；
- 在当前范围里，这不是小程序 backend P0 缺口。

#### 4. 餐饮当前更像产品未开域，不该和交易闭环缺口混排

`pkg-dining/pages/index/index.tsx`、`pkg-dining/pages/merchant-detail/index.tsx` 和 `pkg-dining/pages/checkout/index.tsx` 当前都是 `BaseEmpty` 的“准备中”页。

其中：

- `index` 页本身没有真实 service 调用，只是直接展示占位空态
- `merchant-detail` 和 `checkout` 虽然会在 `initPage` 里调 service，但底层 `merchant-detail.ts`、`checkout.ts` 仍然直接 `resolveMockData(...)`

同时后端当前可见事实是：

- BFF 现有 `purchase/tickets/cms` 都是票务或内容聚合
- 没有独立的 dining controller
- 没有餐饮 merchant detail / checkout / order 的小程序 BFF 读写接口

所以餐饮这条线更接近：

- 业务尚未正式开放域

而不是：

- 前端已经是真页面，只差后端补几个接口。

派单时不应把它和售后、物流、评价这种已上线完整页面放到同一优先级。

#### 5. 分享收益和提现按业务口径排除

`pkg-member/pages/share/index.tsx`、`share-income/index.tsx`、`share-rule/index.tsx`、`withdraw/index.tsx`、`withdraw-records/index.tsx` 当前虽然都还在仓库里，但页面本身都是 `BaseEmpty`“准备中”页，会员中心入口也仍是 `disabled/deferred`。

后端现在能证明的只有：

- CRM profile 聚合里有 `distributionAmountCent`

且没有发现：

- 邀请记录
- 收益流水
- 提现方式
- 提现申请
- 提现审核/到账状态

但按最新业务口径，这条线属于分销模块，本轮直接排除：

- 不继续纳入当前小程序后端 gap；
- 不进入本轮军令部派单；
- 仅保留“仓库里存在占位页和 mock service”的事实记录，避免后续误判成已接入能力。

#### 6. 商城主交易页里的 `mock-data` import 当前只是类型复用，不是运行态 mock

这轮全仓扫描里，`pkg-mall/pages/index/index.tsx`、`products/index.tsx`、`product-detail/index.tsx`、`cart/index.tsx` 以及 `pkg-mall/services/bff-adapter.ts` 仍然会 import `MallProductListData`、`MallProductDetailData`、`MallCartData` 这类 `mock-data` 类型。

但继续往下追源码，当前运行态链路已经是：

- `fetchMallHomeData -> fetchBffMallHome`
- `fetchProductsData -> fetchBffMallProducts`
- `fetchProductDetailData -> fetchBffMallProduct`
- `fetchCartData/addMallCartItem/updateMallCartItem/deleteMallCartItem -> fetchBffMallCart/**`

也就是说：

- mall 页面的 `mock-data` import 现在主要是 UI 类型复用和 `bff-adapter` 目标结构复用，
- 不是仍在偷偷吃本地商品、购物车或商品详情 mock。

这条边界需要单独写清，否则后续很容易因为看见 `mock-data` import，就把商城首页/列表/详情/购物车误判成“还没接真实后端”。

#### 7. 地址管理已经是真实 BFF，本地缓存只是成功后的影子副本

`pkg-order/services/address.ts` 当前已经直接走：

- `fetchBffCrmAddresses`
- `saveBffCrmAddress`
- `setDefaultBffCrmAddress`
- `deleteBffCrmAddress`

并且 `fetchAddressData()` 的注释已经明确：接口失败时由页面异常态承接，不回退本地或 mock 地址。

本地 `MINI_STORAGE_KEYS.orderAddresses` 现在的作用只是：

- 把最近一次成功刷回来的地址列表缓存下来
- 供 `listOrderAddresses/getDefaultOrderAddress` 这类页面内辅助函数复用

所以地址管理这条线当前不能再被归类成 backend gap 或 mock 页面。

同时，`core/services/local-order.ts` 的运行态影响也要收窄表述：

- 当前仓库里 `getLocalOrder(...)` 只被 `pkg-order/services/aftersale-context.ts` 引用
- `resolveAftersaleOrder(...)` 也是“本地订单优先，静态 `orderList` 兜底”

因此 `local-order` 现在造成的污染面主要集中在售后上下文恢复，不应再笼统外推成“整个订单域还在靠本地订单闭环”。

#### 8. `BaseEmpty` 组件本身不是占位页证据，hotel/ticket 已有一批真实链路只是在无数据时显示空态

这轮继续按页面下钻后，可以再排除一类常见误判：

- 页面里出现 `BaseEmpty`
- 不等于这个页面就是 mock 占位

当前已经能从源码直接确认的几类真实链路如下：

1. 酒店主链路已经是真实后端
   - `pkg-hotel/services/index.ts` -> `fetchHotelHomeFromBff`
   - `pkg-hotel/services/room-detail.ts` -> `fetchRoomDetailFromBff`
   - `pkg-hotel/services/checkout.ts` -> `confirmBffOrder + fetchBffCouponAvailable + createBffOrder + payBffOrder`
   - `pkg-hotel/pages/index/index.tsx` 里的 `BaseEmpty` 只在 `products.length === 0` 时出现，含义是“当前条件暂无可订产品”，不是整页占位

2. 门票主交易链路已经是真实后端
   - `pkg-ticket/services/ticket-booking.ts` -> `fetchBffTicketProducts + fetchBffTicketCalendar + quoteBffTickets`
   - `pkg-ticket/services/checkout.ts` -> `confirmBffOrder + fetchBffCouponAvailable`
   - `pkg-ticket/pages/ticket-booking/index.tsx` 里的 `BaseEmpty` 只在 `visibleSections.length === 0` 时出现，含义是“当前日期暂无可订票种”
   - `pkg-ticket/pages/checkout/index.tsx` 里的 `BaseEmpty` 只在 `draftMissing === true` 时出现，含义是“还没先选票”，不是后端未接

3. 门票内容页当前也不只剩 mock
   - `pkg-ticket/services/park-list.ts`、`activity.ts`、`schedule.ts`、`park-detail.ts` 都已经走 `mini-program-ad` 真实读链路
   - `pkg-ticket/pages/park-list/index.tsx`、`activity-list/index.tsx` 的 `BaseEmpty` 只是“当前资源位没有返回内容”时的空态
   - 所以当前票务内容域里真正仍在 mock 的只剩 `park-guide.ts`

4. 订单和我的券页里的空态也不是占位页
   - `pkg-order/pages/index/index.tsx` 的 `BaseEmpty` 对应真实订单列表为空
   - `pkg-member/pages/coupons/index.tsx` 的 `BaseEmpty` 对应真实券列表在当前 tab 下为空

更准确的判断应当是：

- 真正的占位页，当前主要还是 `dining` 和已按业务口径排除的 `share/withdraw`
- `hotel/ticket/order/coupon` 这些页里的 `BaseEmpty` 大多只是“真实接口返回空集或前置草稿缺失”的展示分支

这条边界需要单独写清，否则后续很容易把“无数据空态页”继续误算成 backend gap。

#### 9. 票务内容页当前走的不是 `publicPaths` 公开路由，而是静默 `CSESSION` 后的真实内容接口

继续把票务内容页往后端对齐后，当前真实链路已经能完整串起来：

前端：

- `pages/home/index.tsx`、`pkg-ticket/services/park-list.ts`、`activity.ts`、`schedule.ts`、`park-detail.ts`
- 都通过 `core/services/mini-program-ad.ts` 调：
  - `GET /api/bff/content/mini-program/ads?pagecode=index`
  - `GET /api/bff/content/mini-program/slots/{slotCode}/ads`
  - `GET /api/bff/content/mini-program/ads/{id}`

后端：

- `BffMiniProgramAdController` 已真实提供这 3 组路由
- 但 `MiniProgramSecurityProperties.publicPaths` 当前并没有放开 `/api/bff/content/mini-program/**`

同时前端请求层的实际行为是：

- `request(...)` 默认 `auth: required`
- `ensureCsession()` 会自动调用 `POST /api/bff/auth/mini-program/login`
- 该登录接口本身在 `publicPaths`
- 所以前述内容页并不是“必须先手动点登录”，而是依赖请求层静默换取后端 `CSESSION` 后再读受保护内容接口

因此这条边界应当准确表述为：

- 票务内容页已经接入真实后端内容链路；
- 这些页当前不是匿名公开接口，而是“静默 session 支撑的内容接口”；
- 只要小程序启动或首次业务请求能正常 bootstrap `CSESSION`，首页、热玩、活动、节目单、项目详情就能读到真实内容；
- 当前真正还没进入这条真实内容链路的票务内容页，仍然只有 `park-guide`

这条说明需要保留，否则后续很容易把“没在 `publicPaths`”误判成“票务内容页还没接真实接口”，或者反过来误以为它们是完全匿名公开接口。

还需要额外注明一条时间序覆盖关系：

- `2026-06-07-mini-program-ads.md` 当时把 `/api/bff/content/mini-program/ads/**` 记录成公开 GET；
- 但同日稍后的 `2026-06-07-bff-mini-program-auth-restore.md` 已把 `/api/bff/content/mini-program/ads`、`/ads/{id}` 收回到登录态；
- `2026-06-08-mini-program-slot-ads.md` 新增 `/slots/{slotCode}/ads` 时，也已经按登录态接口验证匿名 `401`。

所以当前 gap 复核应以后两份较新的鉴权记录和现行源码为准，不能再直接沿用 `2026-06-07-mini-program-ads.md` 里“公开广告接口”的早期口径。

### 8.3 本次全量清点结果

为了避免后续继续靠感觉判断“应该只剩这几个 mock 页面”，本次对 `hkp-mp/src` 额外做了一轮全仓清点。

#### 1. 当前全仓剩余 `resolveMockData(...)` service 文件共 17 个

按域分布如下：

- `pkg-order`：7 个
  - `aftersale-apply.ts`
  - `aftersale-list.ts`
  - `aftersale-progress.ts`
  - `aftersale-type.ts`
  - `logistics.ts`
  - `review-create.ts`
  - `review-list.ts`
- `pkg-member`：7 个
  - `member-growth.ts`
  - `share.ts`
  - `share-income.ts`
  - `share-invite.ts`
  - `share-rule.ts`
  - `withdraw.ts`
  - `withdraw-records.ts`
- `pkg-dining`：2 个
  - `checkout.ts`
  - `merchant-detail.ts`
- `pkg-ticket`：1 个
  - `park-guide.ts`

这意味着：

- 当前已知真正还在走 mock service 的页面能力，已经被这 17 个文件完整覆盖；
- 没有再发现新的酒店/商城/票务主交易 service 文件还偷偷走 `resolveMockData(...)`。

#### 2. 继续下钻 `mock-data` 运行态 import 后，静态值依赖面没有继续扩大

这轮再把 `from './mock-data'` 和 `from '@/pkg-*/services/mock-data'` 全仓扫了一遍，并区分了两类情况：

1. 只是类型复用，不是运行态静态值依赖
   - `pkg-mall/pages/index|products|product-detail|cart`
   - `pkg-mall/services/index|products|cart|bff-adapter`
   - `pkg-order/services/address|checkout|cancel`
   - 这些文件当前 import 的是 `type`，或者只是用 `mock-data` 里的 TS 领域结构做类型对齐

2. 运行态确实还在直接吃静态值
   - `pkg-dining/services/merchant-detail.ts`
   - `pkg-dining/services/checkout.ts`
   - `pkg-ticket/services/park-guide.ts`
   - `pkg-order/services/aftersale-list.ts`
   - `pkg-order/services/aftersale-progress.ts`
   - `pkg-order/services/aftersale-type.ts`
   - `pkg-order/services/aftersale-apply.ts`
   - `pkg-order/services/logistics.ts`
   - `pkg-order/services/review-list.ts`
   - `pkg-order/services/review-create.ts`
   - `pkg-order/services/aftersale-context.ts` 的 `orderList` 兜底
   - `pkg-member/services/share*.ts|withdraw*.ts`

补一条容易漏掉的边界：

- `pkg-member/services/member-growth.ts` 虽然没有继续 import 外部 `mock-data`，但文件内部本身就内嵌了整套静态成长值结构，所以它仍然属于真实 mock 页面，不因“没 import mock-data 文件”而排除

因此当前可以更明确地下结论：

- `mock-data` 的运行态值依赖并没有在 hotel/ticket/mall 主交易链路里继续扩散；
- 仍然集中在前面已经记录的 `dining / park-guide / aftersale-logistics-review / member-growth / share-withdraw` 这些域上。

#### 2. 其中有一批是“完整页面但仍吃 mock”，另一批是“纯准备中占位页”

更适合优先打的，是前者：

- 订单售后
- 物流
- 评价
- 成长值
- 园区导览

更像未开域占位的，是后者：

- 餐饮首页/商家详情/确认订单
- 分享收益/收益明细/邀请明细/分享规则（现按分销模块排除）
- 提现申请/提现记录（现按分销模块排除）

所以后续派单不能把这 17 个文件全部按同一优先级处理。

#### 3. 当前另有一批本地态 helper，但不应全部算成 backend gap

本次清点到的本地态 helper 主要有：

- `core/services/local-order.ts`
- `pkg-order/services/aftersale-context.ts`
- `core/services/mall-checkout-draft.ts`
- `pkg-ticket/services/order-draft.ts`
- `pkg-hotel/services/order-draft.ts`
- `pkg-mall/services/favorites.ts`
- `pkg-mall/services/search.ts`
- `pkg-order/services/address.ts`

其中需要分开看：

- `pkg-order/services/address.ts`
  - 已经走真实 BFF 地址接口，只是本地做缓存；
  - 这不是后端接口 gap。
- `core/services/mall-checkout-draft.ts`、`pkg-ticket/services/order-draft.ts`、`pkg-hotel/services/order-draft.ts`
  - 属于跨页面草稿恢复；
  - 这是本地体验增强，不是后端缺口。
- `pkg-mall/services/search.ts`
  - 商品结果已经是真实后端查询；
  - 仅热词和历史保留本地。
- `pkg-mall/services/favorites.ts`
  - 现在是纯本地收藏；
  - 只有在业务要求跨设备同步时，才升级成真实 backend gap。
- `core/services/local-order.ts` + `pkg-order/services/aftersale-context.ts`
  - 会影响售后链路对真实订单对象的命中；
  - 这不是单独接口缺口，但确实会干扰真实闭环，应继续纳入售后派单。

#### 4. 这轮清点后的范围结论

截至当前，可以把 `hkp-mp` 的剩余问题收敛成下面 3 类：

1. 真正优先的 backend P0/P1 gap：
   - 售后
   - 物流
   - 评价
   - 成长值
   - 园区导览（低于交易链路）
   - 收藏（仅在要求跨设备同步时）
2. 已有真实后端主链路，但保留本地辅助状态：
   - 搜索热词/历史
   - 下单草稿
   - 地址缓存
   - 本地订单过渡态
3. 当前更像产品未开域或占位页：
   - 餐饮
   - 分享收益
   - 提现

### 4.1 `crm entries` 当前真实消费面比接口清单更窄，且领券中心 `K币兑换` 与兑换专区不是同一 entry 域

继续下钻 `hkp-mp/src/pkg-member/**` 后，这条边界也需要单独记清：

- `BffCrmEntryController` 当前确实提供了 5 组入口：
  - `/api/bff/crm/entries/mall`
  - `/api/bff/crm/entries/coupons`
  - `/api/bff/crm/entries/exchanges`
  - `/api/bff/crm/entries/hotels`
  - `/api/bff/crm/entries/services`
  - 以及详情路由 `/api/bff/crm/entries/items/{itemNo}`
- 但 `hkp-mp` 当前运行态真正消费到的，只有：
  - `coupon-center.ts -> GET /api/bff/crm/entries/coupons`
  - `exchange.ts -> GET /api/bff/crm/entries/exchanges`
  - 以及两者共用的 `GET /api/bff/crm/entries/items/{itemNo}`
- `fetchBffCrmP1Mall()`、`fetchBffCrmP1Hotels()`、`fetchBffCrmP1Services()` 当前在 `src` 里只有定义，没有页面 consumer，不应误当成当前小程序正在跑的 P0 页面链路。

再把 `items/{itemNo}` 往 caller 面压一层：

- `fetchBffCrmP1Item(itemNo)` 当前真实 caller 只有 `pkg-member/services/exchange.ts`
- 它当前只服务 `/pkg-member/pages/exchange-detail/index`
- `coupon-center`、`mall/hotels/services` 这些入口当前都不会走这条详情路由

所以 `/api/bff/crm/entries/items/{itemNo}` 当前更准确的口径不是“会员功能入口通用详情接口已被多域页面广泛消费”，而是：

- 它当前本质上只是兑换详情页的单点详情源；
- `mall/hotels/services` 入口即使以后要接详情页，也还没有现成页面 caller 证明它们已经复用这条路由。

更关键的是，当前前端自己就存在一条语义错位：

- 兑换专区页 `pkg-member/services/exchange.ts` 用的是 `/api/bff/crm/entries/exchanges`
- 但领券中心 `pkg-member/services/coupon-center.ts` 里的 `K币兑换` tab，用的却是 `/api/bff/crm/entries/coupons`
- 然后再按 `pointsCost > 0` 把 `COUPON` 入口项临时解释成可兑换商品，并跳转到 `/pkg-member/pages/exchange-detail/index?id={itemNo}`

这意味着当前并不是“CRM 入口域已经统一建模，前端只是还没接完页面”，而是：

- `兑换专区` 和 `领券中心-K币兑换` 现在读的不是同一类后台入口数据；
- 如果运营只维护 `EXCHANGE` 入口，领券中心 `K币兑换` tab 可能直接为空；
- 如果运营把可兑换项维护在 `COUPON` 入口里，又会把“领券推荐”和“兑换入口”混到同一域里。
- 更进一步，`member-service` 当前 `CrmMemberRepository.lockKcoinItem(...)` 查询本身就是 `item_type IN ('EXCHANGE', 'COUPON')`，也就是说前端这条混域消费并不会在后端第一时间被阻断，而是已经被后端运行态默许下来。

所以这条当前应定性为：

- 不是后端缺 `/api/bff/crm/entries/**` 路由；
- 而是前端对 `COUPON/EXCHANGE` 两类入口语义的消费不一致；
- 后续要么前端把 `K币兑换` tab 改读 `/api/bff/crm/entries/exchanges`，同时把后端兑换商品查询也收紧到 `EXCHANGE`；要么业务明确后台就以 `COUPON + pointsCost` 承载兑换入口，并把 `EXCHANGE` 域收口掉，不能两套口径并存。

### 4.2 当前还有一批 BFF 能力虽然存在，但没有页面 consumer，不应误算成“前端已接入”

继续按 `src` 实际 consumer 回扫后，还能再压掉一批“后端有能力，所以前端应该已经接上”的误判：

- `fetchBffCrmP1Mall()`、`fetchBffCrmP1Hotels()`、`fetchBffCrmP1Services()` 当前都只有 `core/services/bff-crm-api.ts` 定义，没有页面 consumer
- `fetchBffKcoinLedgers()` 当前也只有 `bff-coupon-api.ts` 定义，`app.config.ts` / `routes.ts` 里没有 K 币流水页
- `refundReturnBffCoupons()` 当前 likewise 只有 service 定义，没有页面直接 caller；现在真实仍停留在“后端为售后/订单链路预留了退券接口”，不是小程序页面已接入能力
- `fetchBffMallRecommendations()` 当前也只有 `bff-mall-api.ts` 定义，推荐页 `pkg-mall/services/recommend.ts` 实际仍在调 `GET /api/bff/mall/products?sort=recommend`

所以这些能力当前更准确的定性是：

- 后端接口面已经存在；
- 但 `hkp-mp` 当前还没有对应页面或调用链；
- 在 gap 复核里应把它们记成“潜在可复用能力”或“后端预留能力”，而不是“当前小程序已接入闭环”。

商城首页还存在一条类似的“字段存在但前端没消费”：

- `BffMallController.home()` 当前会返回 `banners=[]`、`quickEntries=[]`
- `BffMallHomeResponse` 里也保留了 `banners`、`quickEntries` 字段
- 但 `pkg-mall/services/index.ts` 当前并不读取这两个字段，而是：
  - 用 `categories.map(toMallBannerItem)` 组首页 banner
  - 用 `recommendations` 组运营卡片
  - 完全不消费 `quickEntries`

因此商城首页当前真实接入的是 `categories/recommendations/products` 这组链路，不是“后端 `home.banners/quickEntries` 已被前端承接”。这条边界需要保留，避免后续把商城首页广告/快捷入口问题误甩给已经无人消费的字段。

商城推荐页也要单独补一句：

- 后端当前已经有专门的 `GET /api/bff/mall/recommendations`
- 但小程序推荐页 `pkg-mall/pages/recommend` 并没有消费它，而是继续走 `GET /api/bff/mall/products?sort=recommend`

所以如果后续有人去调整 `mall/recommendations` 的返回结构或业务规则，不能直接宣称“推荐页已经接着这条接口”；当前真正接推荐页的是 `mall/products` 的推荐排序分支，不是独立推荐位接口。

### 4.3 已接入主交易页的真实 consumer 仍只吃 schema 的窄子集

继续往 `hotel / ticket / mall` 三条已经接入真实后端的主链路里下钻后，还能再收紧一层“哪些字段已经算前端真实消费面，哪些只是 BFF 已返回但当前页面根本没接”的边界。

`hotel` 这条现在最容易被高估：

- `pkg-hotel/services/bff-api.ts` 当前真正进入页面状态的，主要是：
  - 酒店资料：`hotelId/hotelName/heroTitle/heroSubtitle/address/areaText/introText/introRichText/phoneNumber/galleryImages/checkInTimeText/checkOutTimeText/location/bookingWindowDays/maxRooms`
  - 房型卡片：`roomTypeId/kind/titleTemplate/subtitleTemplate/imageUrl/galleryImages/floorText/areaText/bedText/breakfastText/capacityText/includeText/facilityTags/filterKeys/ratePlans`
  - 房态：`roomTypeId/ratePlanId/date/price/availableStock/saleStatus/stopSell/closedToArrival/closedToDeparture/restrictionReason`
- 但 `BffHotelProfileView.publishStatus/channels/effectiveAt/expiredAt/operator/updatedAt`、`BffHotelRoomView.inventoryType/baseAdultCount/baseChildCount/maxAdultCount/maxChildCount/sortOrder/auditRecords/publishStatus/channels/effectiveAt/expiredAt/operator/updatedAt`、`BffHotelInventoryDayView.marketPrice/safetyStock/minLos/maxLos/operator/updatedAt` 当前都没有页面 consumer。
- 更关键的是，前端入住人数和间夜上限现在仍主要由本地常量收口：
  - `normalizeHotelOccupancy()` 直接按前端常量把 `roomCount <= 3`、`adults <= 4`、`childAges.length <= 3`
  - `calculateHotelNights()` 直接按前端常量把入住间夜截断到 `DEFAULT_MAX_NIGHTS = 7`
  - 页面当前只展示 `capacityText`，并没有把 `baseAdultCount/maxAdultCount` 或 `minLos/maxLos` 真实用于客人数选择器、日期选择器或房型过滤
- 所以酒店链路当前更准确的口径是：主交易链路已经走真实酒店资料、房型和房态接口，但入住人数和间夜约束还没有完整切到后端 schema，很多后台运营字段也还只是“返回了”而不是“页面已消费”。

`ticket` 购票页同样已经是真实商品和库存链路，但页面真实消费面也比 `BffTicketRecords.ProductView / InventoryDayView` 窄得多：

- 当前票务购票页真正依赖的产品字段，基本收敛在：
  - `productCode/title/subtitle/productType/categorySection/tags/badgeText/minPrice/availableDateSummary/entryAddress/servicePhone/notice/refundRule/publishStatus/channels`
  - `skuRules[].id/name/basePrice/maxQuantity/travelerRoles/requiredFields/mobileRequired/certificateRequired/qualificationRule/verificationMethod/refundRule`
  - 日历 `skuId/date/price/availableStock/saleStatus/restrictionReason`
- 但 `coverImages` 当前没有页面 consumer；购票页头图仍优先来自 `fetchPurchaseResources()` 资源位，而不是票务商品图片。
- `admissionMode/capacityMode/stockMode/saleStartAt/saleEndAt/visitStartAt/visitEndAt/blackoutDates/offlineSaleEnabled/offlineIssueMode/posTerminalScope/gateDeviceScope/verificationChannels/idCardVerificationRequired/memberCodeVerificationRequired/manualFallbackEnabled/addons/auditRecords/effectiveAt/expiredAt/operator/updatedAt` 当前都没有进入页面模型。
- SKU 里的 `marketPrice/minQuantity/travelerSlotMode/offlineIdentityRequired`，以及日历里的 `timeSlot/publishStatus/operator/updatedAt` 当前也没有页面 consumer。
- 另外购票页 `parkInfo` 仍主要是一层前端本地壳数据：`name/subtitle/openTime/sellingPoints/bookingTips/warmTips/mapLocation` 还不是后端真实内容；当前只是在真实链路上覆盖了 `heroImages`，并按票种配置局部回填了 `hotline/address/rules/notice`。

所以票务购票页当前也不能简单说成“BFF 商品 schema 已被完整承接”，更准确的说法是：真实票种和库存核心链路已经接入，但 park header 仍主要是前端静态壳，商品和日历字段也只消费了一个窄子集。

`mall` 则要把“主商品 schema”和“购物车 item schema”分开看：

- `pkg-mall/services/bff-adapter.ts` 当前在商品列表/详情真正消费的主要是：
  - `spuId/productCode/title/subtitle/tags/mainImageUrl/galleryImages/shareImageUrl/minPrice/marketMinPrice/marketMaxPrice/salesText`
  - 详情页再额外吃 `couponIds/promotionText/specGroups/skus/shippingRule/detailImages/detailHtml`
- `brandName/merchantId/merchantName/productType/maxPrice/saleStatus/servicePhone/paramGroups/limitPerOrder/afterSaleRule/recommendProductIds/publishStatus/channels` 当前在列表/详情页都没有真实 consumer。
- 更具体地说，`pkg-mall/pages/product-detail/index.tsx` 当前：
  - 客服电话仍是前端常量 `4009778899`
  - 购买草稿里 `merchantName` 直接写死成 `Hello Kitty 官方商城`
  - `canRefund/canAfterSale` 也直接写成 `true`
- 也就是说，商品详情页并没有把 product schema 里的 `servicePhone/merchantName/canRefund/canAfterSale` 走成端到端真实数据；这些能力当前只是在购物车 `BffMallCartItem` 这条专用 schema 里才有页面 consumer。

所以商城现在更准确的边界是：主交易链路已经是真实商品、SKU、购物车和下单确认接口，但“商品列表/详情 consumer”比 `BffMallProduct` schema 窄，客服、商户名和售后能力仍有前端常量或购物车专用数据兜底，不能把整个商品 schema 都算成当前已被前端消费。

### 4.4 `order / coupon / checkout` 当前也只消费了确认单和券资产 schema 的窄子集

继续往统一下单和券资产链路里下钻后，还能再确认一批“接口已接入，但页面真实消费面远小于返回 schema”的边界。

先收一条已经失活的旧面：

- `src/core/services/bff-api.ts` 里仍保留了 `quoteBffPromotion/lockBffPromotion/confirmBffPromotion/releaseBffPromotion/fetchBffAvailableCoupons`
- 但当前 `hkp-mp/src` 下已经没有页面 consumer；当前真实 checkout 和券页都已经改走 `bff-order-api.ts`、`bff-coupon-api.ts`、`ticket-api.ts`
- 所以后续不能再把这组旧 generic wrapper 当成“小程序当前仍在直接消费的 promotion 接口面”

统一订单确认链路当前的真实 consumer 也很窄：

- 商城确认单 `pkg-order/services/checkout.ts` 当前真正只吃：
  - `confirmation.payableAmountCent`
  - `confirmation.discountAmountCent`
  - `confirmation.originalAmountCent`
  - `confirmation.freightAmountCent`
- 酒店确认单 `pkg-hotel/services/checkout.ts` 当前真正只吃：
  - `confirmation.payableAmountCent`
  - `confirmation.discountAmountCent`
- 门票确认单 `pkg-ticket/services/checkout.ts` 当前真正只吃：
  - `confirmation.originalAmountCent`
  - `confirmation.discountAmountCent`
  - `confirmation.payableAmountCent`
  - 报价接口 `quoteBffTickets()` 的 `originalAmountCent/payableAmountCent` 只作为金额兜底
- 也就是说，`BffOrderConfirmResponse.sceneType/channel/paymentChannel/items/quoteSnapshotNo/promotionQuote/context/warnings/confirmedAt` 当前都没有页面 consumer。
- 同样，门票报价后端 `QuoteResponse.items/notices/context` 当前也没有页面 consumer；前端当前只用金额汇总，不展示逐行报价、提示文案或回传上下文。

统一订单创建和支付链路也有类似收窄：

- 商城创建单当前只真正依赖 `order.orderNo` 和 `order.payableAmountCent`
- 酒店创建单当前也只真正依赖 `order.orderNo` 和 `order.payableAmountCent`
- 门票创建单会额外看 `order.orderStatus` 和 `ticketVouchers[]`，用于判断“创建后已出票可直接跳详情”还是“继续拉起支付”
- 但三条链路当前都没有页面去消费 `createResult.confirmation`、`createResult.promotionLock`
- 支付页当前真正只读 `payment.prepay.paymentParams || payment.prepay.payParams`
- `prepay.payNo/channel/amountCent/status/reason` 当前都没有页面 consumer

订单列表和详情链路也并没有把 `BffOrderView` 全量吃完：

- 我的订单列表 `pkg-order/services/index.ts` 当前主要只用：
  - `orderNo/sceneType/orderStatus/payableAmountCent/createdAt`
  - 第一行商品的 `itemName/itemId/skuId/quantity`
  - `context.checkInDate/checkOutDate/visitDate`
- 订单详情 `pkg-order/services/detail.ts` 当前主要只用：
  - `orderNo/sceneType/orderStatus/paymentChannel/channel`
  - `originalAmountCent/freightAmountCent/discountAmountCent/payableAmountCent`
  - `contactName/contactPhone/remark/context/items/ticketVouchers/createdAt/updatedAt`
- `quoteSnapshotNo/promotionSnapshotNo` 当前在订单列表和详情里都没有页面 consumer。
- 票务凭证当前也只归一了 `ticketCode/voucherCode/codeImage/qrImage/qrCodeUrl/ticketStatus/usedNum/totalNum` 这几个字段，`rawFields` 其余内容没有页面直出消费。

券资产和可用券链路的页面消费面同样偏窄：

- 我的优惠券 `pkg-member/services/coupons.ts` 当前真正只消费：
  - `couponNo/couponName/sceneType/couponType`
  - `discountAmountCent`
  - `status`
  - `validStartAt/validEndAt/usedAt`
- `templateNo/thresholdAmountCent/reason/issuedAt/lockedAt/source/sourceName/packageNo/lockedOrderNo/usedOrderNo/refundReturnStatus` 当前都没有页面 consumer。
- 三条 checkout 的可用券视图当前真正只消费：
  - `couponNo/couponName`
  - `thresholdAmountCent`
  - `discountAmountCent/discountAmount`
  - `status/available`
  - `reason/unavailableReason`
  - `validEndAt`
- `templateNo/sceneType/selected/priority/mutexGroup` 当前都没有页面 consumer，也没有把后端互斥组或排序优先级直出给用户。

K 币链路也能再收一层：

- `fetchBffKcoinBalance()` 当前页面只读 `availablePoints ?? pointsBalance`
- `frozenPoints/updatedAt` 当前没有页面 consumer
- `submitMemberKcoinExchange()` 的返回里，页面当前只真正用到了 `afterBalance`
- `exchangeNo/couponNos/packageNos/pointsCost/beforeBalance/status/message/idempotent` 当前都没有页面直出消费

所以 `order / coupon / checkout` 当前更准确的口径是：

- 主闭环已经接到真实统一下单和券资产接口；
- 但前端真实消费的仍然主要是“金额、少量状态、少量路由字段、支付参数、券展示字段”；
- 其余大量确认单、支付单、券资产和兑换响应字段虽然已经由后端返回，但还不能被算成“当前小程序页面已经真实承接”。

### 4.5 `member / crm / mini-program-ad` 当前也只消费了会员资料和广告内容 schema 的窄子集

继续往会员域和内容域下钻后，还能再确认三组“接口已接入，但页面真实消费面比 schema 窄得多”的边界。

先看 `crm/profile / center / member-code`：

- `src/core/services/bff-crm-api.ts` 里虽然定义了完整 `BffCrmProfile/BffCrmCenter/BffCrmMemberCode/BffCrmLegacyBindResult`
- 但会员首页 `pkg-member/services/index.ts` 当前真正只用：
  - `center.profile.couponCount`
  - `center.profile.growthValue`
  - `center.profile.nextLevelGrowth`
  - `center.profile.nextLevelName`
  - `center.profile.levelName`
  - `center.benefits[].benefitNo/benefitTitle/benefitSummary/highlightText`
- `center.levels[]` 当前在会员首页没有页面 consumer，也没有把 `badgeColor/iconUrl/sortOrder/status/startAt/endAt/description` 这类等级/权益运营字段直出给页面。
- 所以 `/api/bff/crm/center` 当前更接近“会员首页摘要 + 权益入口”接口，不该被算成整套等级/权益详情 schema 都已被前端承接。

`crm/profile` 的真实页面消费面也比 schema 窄：

- `pkg-member/services/profile.ts` 当前把 `BffCrmProfile` 收口成 `MemberProfileData` 时，真正只消费：
  - `nickName/avatarUrl/phone`
  - `idCardNo/birthday/gender`
  - `regionName/carPlateNo/onlineStoreUrl`
  - `levelCode/levelNo/levelName/growthValue`
- `couponCount/favoriteCount/distributionAmountCent/status/createdAt/updatedAt` 当前都没有个人资料页 consumer。
- `regionCode/badgeColor/iconUrl/nextLevelCode/nextLevelName/nextLevelGrowth` 当前也没有个人资料页 consumer。
- 更新资料 `updateMemberProfile()` 当前也只真正回传：
  - `nickName/avatarUrl/idCardNo/birthday/gender/regionName/carPlateNo`
- `phone/regionCode/onlineStoreUrl` 虽然还在 `BffCrmProfileUpdateRequest` schema 里，但当前前端没有编辑入口，也不会主动回传。
- `legacy-bind` 当前只真正消费 `bound`；`phone/message/updatedAt` 没有页面 consumer。
- `member-code` 当前也只真正消费 `qrContent`；`legacyBound/updatedAt` 没有页面 consumer。

所以 `/api/bff/crm/profile` 当前更准确的口径是：

- 它已经是真实个人资料接口；
- 但页面当前只承接了“头像/昵称/手机号/少量资料字段/会员等级摘要”这一层；
- 还不能把整份 CRM profile schema 都算成当前页面已真实消费。

`crm` 这条线的写接口和辅助页还要再收一层：

- 老会员绑定页当前只收一个手机号，提交成功后页面只展示固定“绑定成功”toast。
- `bindLegacyMember()` 当前在 service 里也只真正消费 `CrmLegacyMemberBindView.bound`，随后立刻重新拉 `fetchBffCrmProfile()` 回写全局会员态。
- 也就是说，`memberNo/legacyMemberNo/phone/message/updatedAt` 虽然已经由 `/api/bff/crm/legacy-bind` 返回，但当前没有页面 consumer。
- 会员码页当前也只真正消费 `CrmMemberCodeView.qrContent` 来绘二维码；`memberNo/legacyBound/legacyMemberNo/updatedAt` 当前都没有页面 consumer。
- 地址管理虽然已经是实打实的真实 BFF 链路，但当前 `toAddressSummary()` 真实只消费：
  - `addressNo/contactName/phone`
  - `provinceName/cityName/districtName/detailAddress`
  - `defaultAddress`
- `memberNo/provinceCode/cityCode/districtCode/status/createdAt/updatedAt` 当前都没有地址页 consumer。
- 更关键的是，地址保存当前也只真正回传：
  - `contactName`
  - `phone`
  - `provinceName`（前端把整段 `region/locationAddress` 扁平塞到这里）
  - `detailAddress`
  - `defaultAddress`
- `provinceCode/cityCode/cityName/districtCode/districtName` 虽然还在 `CrmMemberAddressUpdateRequest` schema 里，但当前前端不会主动回传。
- 地址编辑页里的 `locationName/locationAddress/latitude/longitude/tag` 现在也都只停留在前端本地表单态，保存时并不会进入 BFF 请求。

所以 `crm/legacy-bind`、`crm/member-code`、`crm/addresses` 当前更准确的口径是：

- 它们都已经是真实小程序 CRM 链路；
- 但前端真实承接的仍只是“绑定成功状态、会员码正文、扁平收货地址”这一层；
- 还不能把整份 legacy-bind/member-code/address schema 都算成当前页面已真实消费或已全量写入。

`mini-program-ad` 这条内容链路也一样：

- 当前 `fetchMiniProgramPageAds()` 的真实 pagecode 只有 `index`；`schedule` 独立页兜底找节目单广告时，仍是回首页广告聚合里找 `index_schedule`。
- `MiniProgramAdPageAdsResponse.page` 当前没有页面 consumer。
- `MiniProgramAdSlotAdsView` 当前真正用到的主要是 `slotCode/slotName/ads`，以及在 helper 里排序时读 `sortOrder`；`pageId/pageName/status/fieldConfig/description` 当前没有页面 consumer。
- 首页和票务内容页当前真正消费 `MiniProgramAdView` 的字段，主要收敛在：
  - 身份/排序：`id/adNo/adCode/sortOrder`
  - 标题文案：`title/adName/subtitle/content/badgeText/description`
  - 正文：`richText/richTextHtml`
  - 图片：`imageUrl/mobileImageUrl/backgroundImage/materialImage/iconImage`
  - 跳转：`jumpType/jumpTarget/jumpPath/jumpMiniProgramAppId/jumpAppId/jumpUrl/jumpCustomValue`
  - 时间：`effectiveAt/expiredAt`
- `pageId/pageCode/pageName/slotId/status` 当前都没有页面 consumer。
- `fetchMiniProgramAdDetail()` 当前真实 caller 也只落在：
  - `pkg-ticket/services/activity.ts`
  - `pkg-ticket/services/park-detail.ts`
  - `pkg-ticket/services/schedule.ts`
  也就是活动详情、热玩详情、节目单三类富文本详情页。

所以 `mini-program-ad` 当前更准确的口径是：

- 它已经是首页和票务内容页的真实内容链路；
- 但当前前端承接的仍主要是“标题、图片、日期、跳转目标、富文本正文”这一组内容字段；
- 广告页/资源位/广告管理 schema 里的大量后台元数据，还不能被算成当前页面都已真实消费。

这组结论对应一个很实际的约束：

- 后续如果只是改 `crm/profile|center` 的未消费元数据，或改 `mini-program-ad` 的后台管理字段，不应直接夸大成“小程序页面已受影响”；
- 但凡碰到当前已消费的 `couponCount/growthValue/benefitTitle`、资料页可编辑字段、`qrContent`、广告 `title/image/jump/richText/effectiveAt/expiredAt`，仍然属于当前活跃契约面。

### 4.6 `auth/member-status` 与 `purchase/resources` 当前也只消费了登录态和购票头图的窄子集

继续往登录态和购票资源位这两条活跃链路下钻，还能再收两组被高估的接口面。

先看 `auth/member-status`：

- `fetchBffMemberStatus()` 当前只有 `core/services/auth.ts` 在调用，页面没有直接 consumer。
- 这条接口当前真实用途只是：
  - 判断 `memberLoggedIn`
  - 把 `memberInfo` 归一成全局 `rootStore.memberInfo`
- `buildLoginProfileFromMemberInfo()` 当前真正只消费：
  - `phone`
  - `nickName`
  - `avatarUrl`
  - `levelCode/levelName/levelNo`
  - `growthValue`
- `birthday/gender/badgeColor/iconUrl/status` 当前都没有页面 consumer。
- 并且这条链路还有一个更窄的事实约束：
  - 如果 `memberInfo.phone` 为空，前端直接返回 `undefined`
  - 最终 `member/status` 在当前前端运行态里，本质上是“当前 BFF token 是否已关联到带手机号的会员资料”这一层判断，而不是一份会被页面完整展示的会员摘要 schema。

`mini-program/phone/authorize` 也一样：

- `loginWithPhoneNumber()` 当前虽然会调用 `authorizeBffMiniProgramPhone()`
- 但成功后真正起决定作用的还是 `syncMemberStatus()`
- `BffPhoneAuthorizeResponse.platform/phoneNumber/purePhoneNumber/countryCode/profile` 当前都没有页面直出 consumer
- 这条响应当前更像“授权写入成功后的后端回执”，而不是前端会直接渲染的资料接口

所以 `auth/member-status` 和 `mini-program/phone/authorize` 当前更准确的口径是：

- 它们已经是当前小程序登录态闭环的真实后端链路；
- 但前端真实承接的只有“是否已成为带手机号会员”和“少量全局会员摘要字段”；
- 还不能把整份 `memberInfo` 或手机号授权响应 schema 都算成当前页面已真实消费。

再看 `purchase/resources`：

- `fetchPurchaseResources()` 当前只有 `pkg-ticket/services/ticket-booking.ts` 在调用。
- `fetchCmsResourceSlot()` 当前只有 service 定义，没有页面 consumer。
- `BffPurchaseController.resources` 返回的是完整 `CmsResourceSlotView`：
  - `slotNo/sceneType/pageCode/slotCode/slotName`
  - `imageUrl/mobileImageUrl`
  - `linkType/linkTarget`
  - `sortOrder/status/holidayAvailable/startAt/endAt/description`
- 但购票页当前真正只消费：
  - `status`
  - `mobileImageUrl || imageUrl`
- 这条链路当前只被 `resolveHeroImages()` 用来生成购票页 `parkInfo.heroImages`，其余：
  - `slotNo/sceneType/pageCode/slotCode/slotName`
  - `linkType/linkTarget`
  - `sortOrder`
  - `holidayAvailable/startAt/endAt`
  - `description`
  当前都没有页面 consumer。

所以 `purchase/resources` 当前更准确的口径是：

- 它已经是购票首页真实资源位链路；
- 但当前前端只把它当成“购票页头图补充源”使用；
- 不能把整套 CMS 资源位 schema 都算成购票页已真实承接，更不能把 `fetchCmsResourceSlot()` 误记成当前活跃页面接口。

### 4.7 `auth` 会话链路与旧 `purchase/cms` 接口当前也有一层“存在但无页面 consumer”

再往下收一层后，还能确认几条“接口还在、schema 还在，但当前 hkp-mp 运行态并没有页面直接消费”的边界。

先看 `auth` 会话链路：

- 小程序 `POST /api/bff/auth/mini-program/login` 当前不是页面主动调用，而是 `core/request/index.ts` 里的 `requestCsessionToken()` 在 `ensureCsession()/bootstrapCsession()` 里内部触发。
- `AuthTokenResponse` 当前真实消费的字段也只收敛在：
  - `accessToken`
  - `refreshToken`
  - `signSecret`
- `tokenType/expiresIn/refreshExpiresIn` 当前都没有页面 consumer，也没有独立 session UI 去展示剩余有效期。
- `refreshBffAuthSession()` 这个导出 wrapper 当前没有页面 caller；真实 refresh 走的是 request 层内部 `requestRefreshToken()`。
- `logoutBffAuthSession()` 当前也只有 `core/services/auth.ts -> logout()` 一处 caller，不是页面直接消费完整登出响应。
- `fetchBffModules()` 当前只有 service 定义，没有页面 consumer。

所以 `auth` 这条链路当前更准确的口径是：

- 登录、刷新、登出都已经是真实后端会话链路；
- 但当前前端真实承接的只是“拿 token / 刷 token / 清本地会话 / 触发会员态同步”这一层；
- 不能把整份 auth token schema 或 `modules` 聚合接口都算成当前活跃页面契约面。

`BffController` 和旧 `pay` 聚合接口也要再收一层：

- `fetchBffAdminConfigDefaults()` 当前只有 service 定义，没有页面 caller。
- `GET /api/bff/admin-config/defaults` 真实返回的 `AdminConfigSnapshot` 也只有 `module/settings` 一层聚合快照；当前 `hkp-mp` 没有任何页面会直接消费后台默认配置。
- `createBffPrepayOrder()` 和 `fetchBffPaymentStatus()` 当前同样只有 service 定义，没有页面 caller。
- 当前小程序真实支付闭环已经全部收敛到 `core/services/bff-order-api.ts -> payBffOrder(orderNo)`，再由 `/api/bff/orders/{orderNo}/pay` 返回 `paymentParams/payParams` 给页面。
- 也就是说，`POST /api/bff/pay/prepay` 和 `GET /api/bff/pay/payments/{payNo}` 这组旧 generic pay 接口虽然还保留在 `BffPayController`，但当前 `hkp-mp` 已经没有页面直接消费这条 schema。

所以这一层当前更准确的口径是：

- `modules`、`admin-config/defaults`、旧 generic `pay` 接口都还存在；
- 但它们当前都不应再算成小程序页面正在真实使用的活跃接口面；
- 当前页面级真实支付契约应继续以统一订单 `/api/bff/orders/{orderNo}/pay` 为准。

再看旧 `purchase/cms` 接口：

- 当前 `hkp-mp/src` 里已经找不到任何 `purchase/menus` 或 `purchase/menus/{menuNo}` 的 caller。
- `PurchaseMenuItemView.menuNo/sceneType/menuName/subtitle/imageUrl/linkType/linkTarget/priceCent/originalPriceCent/badgeText/sortOrder/status/holidayAvailable/startAt/endAt/description/productType/categorySection/publishStatus` 这整套购票菜单 schema，当前都没有页面 consumer。
- `BffPurchaseController.menus/menuDetail` 因此更准确的口径是：
  - 后端接口仍存在，兼容旧购票页/旧路由；
  - 但当前 `hkp-mp` 主购票链路已经不再直接消费这条 schema。

`cms/resources` 这组接口也要分开看：

- `fetchCmsResourceSlot()` 当前只有 service 定义，没有页面 caller。
- 也就是说，`GET /api/bff/cms/resources/{slotCode}` 当前并不是小程序活跃页面接口。
- 连同上一节已确认的 `purchase/resources` 窄消费面，现在更准确的口径是：
  - 购票页活跃的只有 `purchase/resources` 里的一层头图消费；
  - `cms/resources/{slotCode}` 和 `purchase/menus/**` 当前都不应再算成小程序页面正在真实使用的接口面。

### 4.8 `ticket/hotel` 低层 helper 与后端详情路由当前也不等于页面活跃契约面

再往票务和酒店链路里压一层，还能确认两组“后端接口存在，前端 helper 也在，但当前页面实际消费面更窄”的边界。

先看票务：

- 后端 `BffTicketController` 当前仍保留：
  - `GET /api/bff/tickets/products`
  - `GET /api/bff/tickets/products/{productCode}`
  - `GET /api/bff/tickets/products/{productCode}/calendar`
  - `POST /api/bff/tickets/quote`
- 但当前 `hkp-mp` 的 `pkg-ticket/services/ticket-api.ts` 只定义了：
  - `fetchBffTicketProducts()`
  - `fetchBffTicketCalendar()`
  - `quoteBffTickets()`
- 也就是说，后端 `GET /api/bff/tickets/products/{productCode}` 详情路由虽然存在，但当前 `hkp-mp` 根本没有 caller。
- 当前票务主链路真实消费仍然只落在：
  - 购票页列表商品
  - 按日期拉库存日历
  - 下单前报价
- 并且购票页当前对 `BffTicketProduct` 的真实消费仍主要收敛在：
  - `productCode/title/subtitle/productType/categorySection`
  - `coverImages/tags/badgeText`
  - `minPrice/maxPrice`
  - `entryAddress/servicePhone/notice/refundRule`
  - `skuRules/channels/publishStatus`
- `saleStatus/availableDateSummary` 这类字段虽然也在 schema 里，但当前页面主闭环并不以它们作为独立页面契约锚点。

所以票务这条线当前更准确的口径是：

- 活跃页面链路是 `products + calendar + quote`；
- `products/{productCode}` 详情接口当前不属于 `hkp-mp` 活跃页面接口面；
- 不应把后端完整 ticket detail schema 直接当成当前小程序页面已承接的事实。

再看酒店：

- 当前 `pkg-hotel/services/bff-api.ts` 虽然导出了 `fetchBffHotelRooms()` 和 `fetchBffHotelDetail()`。
- 但 `rg` 结果表明，这两个 export 当前都只在同文件内部被 `fetchHotelHomeFromBff()` 和 `fetchRoomDetailFromBff()` 调用，页面并不会直接调用它们。
- 当前酒店页面真实承接的是这两个聚合函数吐出的：
  - `HotelHomeData`
  - `HotelRoomDetailData`
- 也就是说，页面并不是直接消费 `BffHotelProfileView/BffHotelRoomView/BffHotelDetailResponse` 原始 schema。
- 后端 `BffHotelController` 虽然保留了：
  - `GET /api/bff/hotels`
  - `GET /api/bff/hotels/{hotelId}`
  - `GET /api/bff/hotels/{hotelId}/rooms`
  - `GET /api/bff/hotels/{hotelId}/inventory`
- 但当前页面真正锚定的契约，是前端聚合层最终映射后的：
  - 酒店卡片数据
  - 房型详情数据
  - 结算前统一订单数据

所以酒店这条线当前更准确的口径是：

- 低层酒店 BFF helper 虽然存在，但当前更多是前端聚合层内部实现细节；
- 页面活跃契约面应以 `fetchHotelHomeFromBff()/fetchRoomDetailFromBff()` 最终产出的聚合模型为准；
- 不应把 `BffHotelProfileView/BffHotelRoomView` 的全部字段都直接记成“页面已真实消费”。

### 4.9 `files/images` 与 `xxl-job/holiday/sync` 当前更像单点 helper，不是常规页面接口面

继续把边界往 helper 层压，还能再确认两条“接口存在，但当前页面消费面很窄甚至没有 caller”的链路。

先看 `files/images`：

- `uploadBffImage()` 当前在 `hkp-mp/src` 里只有一个真实 caller：`pkg-member/services/profile.ts` 的头像上传。
- 当前前端上传成功后真正只消费 `imageUrl`，随后立刻再调用 `updateMemberProfile({ avatarUrl })` 写回会员资料。
- `parseBffImageUploadPayload()` 里兼容的 `success/code/message/msg/errMsg/data` 这些宽松响应形态，当前都只是上传 helper 的兼容解析逻辑，不是页面直接消费的契约面。
- 所以 `POST /api/bff/files/images` 当前更准确的口径是：
  - 它已经是真实上传链路；
  - 但当前页面真实承接的只有“返回一个可回填头像的 `imageUrl`”这一层；
  - 不能把上传 helper 里兼容的整套宽松 payload 都算成当前小程序页面契约。

再看 `xxl-job/holiday/sync`：

- `syncBffHoliday()` 当前只有 `core/services/bff-api.ts` 的 service export，没有任何页面 caller。
- 后端 `POST /api/bff/xxl-job/holiday/sync` 当前更像“受控调试/后台触发的 job 代理接口”，不是常规用户页会直接触发的能力。
- 所以这条接口当前更准确的口径是：
  - 路由仍存在；
  - 但不应被算成当前 `hkp-mp` 活跃页面接口面。

### 4.10 `mini-program-ad` 当前真实 caller 地图也比 export 面更窄

把 `core/services/mini-program-ad.ts` 的 export 和 caller 对齐后，还能再收一层内容域 helper 面。

- `fetchMiniProgramPageAds(pagecode)` 当前真实 caller 只有两个：
  - `/pages/home/index`
  - `pkg-ticket/services/schedule.ts`
- 并且两个 caller 当前都没有传自定义 `pagecode`，实际都只在读默认 `index` 页广告聚合。
- 也就是说，`fetchMiniProgramPageAds()` 现在不是一个被多个页面码广泛消费的内容平台接口，而主要是：
  - 首页广告聚合源
  - 节目单页兜底找 `index_schedule` 广告 ID 的辅助源

- `fetchMiniProgramSlotAds(slotCode)` 当前真实 caller 也只有两个：
  - `pkg-ticket/services/park-list.ts`
  - `pkg-ticket/services/activity.ts`
- 这说明 `/api/bff/content/mini-program/slots/{slotCode}/ads` 当前主要只承担：
  - 热玩列表“查看更多”
  - 活动/推荐列表“查看更多”
- 它现在不是首页主体渲染源，也不是一个被多域页面广泛消费的通用列表接口。

- `fetchMiniProgramAdDetail(id)` 当前真实 caller 只有三个：
  - `pkg-ticket/services/activity.ts`
  - `pkg-ticket/services/park-detail.ts`
  - `pkg-ticket/services/schedule.ts`
- 也就是说，广告详情路由当前主要只承接：
  - 活动详情
  - 热玩详情
  - 节目单富文本详情

- `hasMiniProgramSlotAds()` 当前只有 export，没有任何 caller。

所以 `mini-program-ad` 这条线当前更准确的口径是：

- 它确实已经是首页和票务内容页的真实内容域；
- 但 helper export 面比真实 caller 面要宽，当前活跃调用实际上只集中在首页广告聚合、两个“查看更多”列表页和三个富文本详情页；
- 不应把未被 caller 的 helper 或“任意 pagecode/slotCode 都已被页面广泛消费”当成当前事实。

### 4.11 `ad-click` 当前只是首页单点前端跳转 helper，不是 BFF 点击上报链路

把首页广告入口再往“点击动作”这层压，还能再收掉一个容易被高估的接口面。

- `resolveMiniProgramAdClickTarget()` 当前真实 caller 只有一个：`/pages/home/index`。
- `adClick()` 当前真实 caller 也只有一个：`/pages/home/index`。
- 这两个 helper 当前主要做的是：
  - 小程序内部页面跳转
  - 外部小程序跳转
  - H5 链接复制
  - 地址导航
  - 电话拨打
  - 富文本详情页跳转
- 它们当前都只是前端本地动作编排，不会再额外调用任何“广告点击上报” BFF 接口。

再对后端源码做反查：

- 当前 `BffMiniProgramAdController` 只有 3 条读接口：
  - `GET /api/bff/content/mini-program/ads`
  - `GET /api/bff/content/mini-program/slots/{slotCode}/ads`
  - `GET /api/bff/content/mini-program/ads/{id}`
- 仓库里没有扫到小程序广告点击上报类 BFF 路由，也没有 `report/track/click` 这一类内容域点击接口实现。

所以 `mini-program-ad` 这条线现在更准确的口径还要再补一条：

- 首页广告点击当前已经是真实运营配置驱动，但点击动作本身仍是纯前端承接；
- 后端当前只承担读接口，不承接点击上报；
- 不应把“广告已可点击”误记成“广告点击统计/上报链路已存在”。

### 4.12 `orders/cancel|refunds|submit` 当前也不是完整售后链路，而是单点订单动作

把统一订单动作再往 caller 面压，还能再收掉一层“接口存在就等于页面闭环”的误判。

- `submitBffOrder()` 当前只有 `core/services/bff-order-api.ts` export，在 `hkp-mp/src` 里没有任何 caller。
- 这说明 `POST /api/bff/orders/submit` 虽然 helper 还在，但当前不属于小程序活跃页面链路。

- `cancelBffOrder()` 当前真实 caller 只有 `pkg-order/services/cancel.ts`。
- 这条链路当前对应的是“未支付订单取消页”，真实承接也很窄：
  - 先读 `GET /api/bff/orders/{orderNo}`
  - 再调用 `POST /api/bff/orders/{orderNo}/cancel`
- 它不是完整售后链路，只是待支付订单的单点取消动作。

- `refundBffOrder()` 当前真实 caller 也只有一个：`pkg-order/pages/detail/index.tsx`。
- 当前页面行为是：
  - 在订单详情页 `primaryActionType === 'refund'` 时弹确认框
  - 直接调用 `POST /api/bff/orders/{orderNo}/refunds`
  - 然后重新读取 `GET /api/bff/orders/{orderNo}`
- 这说明当前 `/refunds` 已经是一个真实后端动作，但它只是订单详情页“整单退款按钮”的单点闭环，不等于 `aftersale-type/apply/list/progress` 这些售后页已经接通。

再和后端对照：

- `BffOrderController` 当前确实有 `POST /api/bff/orders/{orderNo}/refunds`
- `order-service` 也确实有内层 `POST /orders/{orderNo}/refunds`
- 但当前前端售后分包仍然保留 mock service，没有把这条退款动作扩展成完整售后读写模型。

所以订单域现在更准确的口径还要补一条：

- `/api/bff/orders/{orderNo}/cancel` 和 `/api/bff/orders/{orderNo}/refunds` 都已经是真实动作路由；
- 但它们当前只承接“取消页”和“订单详情页单点退款按钮”；
- 不应把已有 `refunds` 路由误记成“小程序售后页已经闭环”；
- `aftersale-*` 仍然是独立的 member 侧售后能力缺口。

### 4.13 `phone-authorize / member-code / legacy-bind` 当前也都是单点入口，不是通用会员详情接口面

继续往会员鉴权和会员码链路压，还能再收掉一层“后端字段很多，所以页面都在吃”的误判。

先看手机号授权：

- `authorizeBffMiniProgramPhone()` 当前真实 caller 只有 `core/services/auth.ts -> loginWithPhoneNumber()`
- `loginWithPhoneNumber()` 当前真实 caller 只有 `core/components/LoginPopup/index.tsx`
- 当前页面行为是：
  - 登录弹窗拿微信手机号 `code`
  - 调 `POST /api/bff/auth/mini-program/phone/authorize`
  - 随后立刻调用 `syncMemberStatus() -> GET /api/bff/auth/member/status`
- 这说明手机号授权接口当前更准确的口径是：
  - 它只是登录弹窗的单点确认动作；
  - 前端并不直接把授权响应里的会员资料当成页面事实源；
  - 当前真正的会员资料事实源仍然是后续 `member/status` 同步结果。

再看会员码：

- `fetchBffCrmMemberCode()` 当前真实 caller 只有 `pkg-member/services/member-code.ts`
- `fetchMemberCode()` 当前真实 caller 只有 `/pkg-member/pages/member-code/index`
- 当前页面还固定附带 `cacheBuster=Date.now()`，随后只真正消费 `qrContent`
- 所以 `/api/bff/crm/member-code` 当前不是一个被多处页面复用的会员身份详情接口，而只是“中间会员码页单点取码接口”。

最后看老会员绑定：

- `bindBffCrmLegacyMember()` 当前真实 caller 只有 `pkg-member/services/profile.ts -> bindLegacyMember()`
- `bindLegacyMember()` 当前真实 caller 只有 `/pkg-member/pages/legacy-bind/index`
- 当前前端对 `POST /api/bff/crm/legacy-bind` 的真实消费也很窄：
  - 只用 `result.bound` 判断绑定态
  - 然后立刻重新拉 `GET /api/bff/crm/profile`
  - 再同步一次 `member/status`

所以这 3 条路由当前更准确的统一口径是：

- `phone-authorize` 是登录弹窗单点动作；
- `member-code` 是会员码页单点读接口；
- `legacy-bind` 是老会员绑定页单点动作；
- 它们都不应被记成“通用会员资料聚合接口面”；
- 当前页面真正长期承接的资料事实源，仍是 `member/status`、`crm/profile` 和少量同步后的全局会员态。

### 4.14 `member/coupons | coupon-packages | kcoin | addresses` 当前也都是单页动作，不是通用会员域接口面

再往会员资产和地址管理压，还能把一组“路由真实存在，但实际只服务单页动作”的接口面收窄下来。

先看我的券和领券中心：

- `fetchBffMemberCoupons()` 当前真实 caller 只有 `pkg-member/services/coupons.ts`
- 它当前只服务 `/pkg-member/pages/coupons/index`
- 所以 `GET /api/bff/member/coupons` 当前更准确的口径是“我的优惠券页单点读接口”，不是一个被多处会员页复用的通用券资产入口。

- `fetchBffMemberCouponPackages()` 和 `claimBffCoupon()` 当前真实 caller 只有 `pkg-member/services/coupon-center.ts`
- 它们当前只服务 `/pkg-member/pages/coupon-center/index`
- 所以：
  - `GET /api/bff/member/coupon-packages`
  - `POST /api/bff/promotion/coupons/claim`
  当前都还是领券中心页的单点查询/领取动作，不应再泛化成“会员域已广泛承接券运营接口”。

再看可用券和 K 币：

- `fetchBffCouponAvailable()` 当前真实 caller 只有 3 个 checkout service：
  - `pkg-order/services/checkout.ts`
  - `pkg-hotel/services/checkout.ts`
  - `pkg-ticket/services/checkout.ts`
- 这说明 `GET /api/bff/promotion/coupons/available` 当前本质上只是 3 条结算链路的优惠试算辅助接口，不是一个独立的“优惠券选择器页面接口”。

- `fetchBffKcoinBalance()` 和 `exchangeBffKcoin()` 当前真实 caller 只落在 `pkg-member/services/exchange.ts`
- 其中：
  - `fetchBffKcoinBalance()` 只用于兑换详情页展示当前可用 K 币
  - `exchangeBffKcoin()` 只用于兑换详情页提交兑换
- 所以：
  - `GET /api/bff/member/kcoin/balance`
  - `POST /api/bff/member/kcoin/exchanges`
  当前更准确的口径是兑换详情页单点读写动作，不是独立的“会员钱包/资产总览”接口面。

最后看地址管理：

- `saveBffCrmAddress()`、`setDefaultBffCrmAddress()`、`deleteBffCrmAddress()` 当前真实 caller 都只落在地址管理分包：
  - `/pkg-order/pages/address/index`
  - `/pkg-order/pages/address-edit/index`
- 并且当前前端每次写入后都会立刻重新拉一遍 `fetchBffCrmAddresses()` 刷整表，而不是广泛复用单条保存/默认返回值做多页同步。

所以这组接口当前更准确的统一口径是：

- 它们都已经是真实后端路由；
- 但当前主要承接“我的券页 / 领券中心页 / 兑换详情页 / 地址管理页”这些单页动作；
- 不应把它们误记成更广的“会员资产总域接口面已经被多页完整复用”。

### 4.15 `mall/categories | mall/gifts/available | mall/cart/count` 当前也都有明确的窄 caller 面

商城剩余 helper 再往 caller 面压，还能把几条“看起来像通用商城基础接口”的路由收得更准。

先看分类：

- `fetchBffMallCategories()` 当前真实 caller 只有两个 service：
  - `pkg-mall/services/category-list.ts`
  - `pkg-mall/services/category.ts`
- 这说明 `GET /api/bff/mall/categories` 当前主要只服务：
  - 分类总览页
  - 分类聚合页
- 它现在不是商城首页主体接口，也不是一个被多域页面广泛复用的全局分类基础接口。

再看赠品：

- `fetchBffMallAvailableGifts()` 当前真实 caller 只有 `pkg-mall/services/gift-select.ts`
- 它当前只服务赠品选择页，通过 `giftProductIds` 再和 `mall/products` 结果二次 join 出赠品列表。
- 所以 `GET /api/bff/mall/gifts/available` 当前不是一个被购物车、详情页、结算页广泛复用的通用赠品域接口，而是赠品选择页单点数据源。

最后看购物车数量：

- `fetchBffMallCartCount()` 当前真实 caller 只有 `pkg-mall/services/cart.ts -> fetchMallCartCount()`
- 但它随后会被 `useMallCartCount()` 这个 hook 复用到 4 个商城页：
  - `/pkg-mall/pages/index/index`
  - `/pkg-mall/pages/category/index`
  - `/pkg-mall/pages/products/index`
  - `/pkg-mall/pages/product-detail/index`
- 所以 `GET /api/bff/mall/cart/count` 当前更准确的口径是：
  - 它确实不是单页接口；
  - 但当前作用域也只限于商城分包内部的购物车角标同步；
  - 还不是一个全局 tabBar、首页主包、会员中心等跨域统一角标接口。

所以商城这组路由现在更准确的统一口径是：

- `mall/categories` 主要是分类页数据源；
- `mall/gifts/available` 主要是赠品选择页数据源；
- `mall/cart/count` 主要是商城分包内部购物车角标 hook 数据源；
- 不应再把它们统称成“商城基础通用接口已被全站广泛消费”。

### 4.16 `mall/home | mall/products/{spuId} | orders?sceneType` 当前也都是聚合页或单点预览数据源，不是更广域接口面

继续往商城首页、商品详情和订单首页这组活跃路由压 caller 面，还能再收窄一层。

先看商城首页：

- `fetchMallHomeData()` 当前真实 caller 只有 `/pkg-mall/pages/index/index`
- 它内部唯一真实后端源就是 `fetchBffMallHome()`
- 所以 `GET /api/bff/mall/home` 当前更准确的口径是商城首页单点聚合页数据源，不是一个被商城详情、分类页、购物车页、结算页广泛复用的通用商城聚合接口。

并且这条首页链路当前真实消费面也很窄：

- `categories` 被前端拆成 `banners + categories`
- `recommendations` 被前端裁成最多 3 张 `promos`
- `products` 被前端裁成首页商品卡片
- `quickEntries` 当前没有页面 consumer

再看商品详情：

- `fetchProductDetailData()` 当前真实 caller 只有 4 处：
  - `/pkg-mall/pages/product-detail/index`
  - `/pkg-mall/pages/index/index` 的快速加购/选规格
  - `/pkg-mall/pages/category/index` 的快速加购/选规格
  - `/pkg-mall/pages/products/index` 的快速加购/选规格
- 这说明 `GET /api/bff/mall/products/{spuId}` 当前真实承接的页面面其实也很明确：
  - 一个商品详情页
  - 三个商品列表态里的快速规格预览/加购动作

所以这条路由当前不应被记成“商城全域商品原始 schema 已被多模块完整消费”，而更像“详情页 + 快速 SKU 弹窗”的单点详情源。

最后看订单列表：

- `fetchOrderHomeData()` 当前真实 caller 只有 `/pkg-order/pages/index/index`
- 它内部只是并行调用 3 次 `fetchBffOrders(sceneType)`：
  - `TICKET`
  - `MALL`
  - `HOTEL`
- 然后把三种业态结果聚合成订单首页 tabs/sections

所以 `GET /api/bff/orders?sceneType=...` 当前更准确的口径是：

- 它已经是真实订单列表路由；
- 但当前主要只服务订单首页聚合列表；
- 还不是一个被退款页、售后页、物流页、评价页等多处复用的广义“订单 feed 接口面”。

### 4.17 `mall/products | mall/cart/**` 当前也主要只服务商品流和购物车页动作，不是更广的商城域接口面

再往商城列表和购物车动作压一层，还能把两个看起来很“通用”的接口面再收窄。

先看商品列表：

- `fetchBffMallProducts()` 当前真实 caller 主要集中在 5 个 service：
  - `pkg-mall/services/products.ts`
  - `pkg-mall/services/search.ts`
  - `pkg-mall/services/recommend.ts`
  - `pkg-mall/services/category.ts`
  - `pkg-mall/services/gift-select.ts`

这 5 条 caller 当前分别对应：

- 商品列表页
- 搜索页相关商品
- 推荐商品页
- 分类聚合页商品流
- 赠品选择页商品 join

所以 `GET /api/bff/mall/products` 当前更准确的口径是：

- 它已经是真实商品列表路由；
- 但当前主要承接“商品卡片流”；
- 还不是一个被筛选弹层、营销专题页、购物车推荐、订单补购页等更广域页面统一复用的全商城列表基础接口。

再看购物车：

- `fetchCartData()` 当前真实 caller 只有 `/pkg-mall/pages/cart/index`
- `updateMallCartCheckedItems()` 和 `deleteMallCartItems()` 当前真实 caller 也都只落在购物车页
- `updateMallCartItem()` 除了购物车页，当前没有其它页面 caller
- `addMallCartItem()` 当前真实 caller 只有 4 处：
  - `/pkg-mall/pages/index/index`
  - `/pkg-mall/pages/category/index`
  - `/pkg-mall/pages/products/index`
  - `/pkg-mall/pages/product-detail/index`

所以 `GET/POST/PATCH/DELETE /api/bff/mall/cart/**` 当前更准确的统一口径是：

- 它们都已经是真实后端购物车路由；
- 但当前页面面也很明确：
  - `GET /api/bff/mall/cart` 主要只服务购物车页
  - `POST /api/bff/mall/cart/items` 主要只服务 4 个商城商品流里的加购动作
- `PATCH/DELETE /api/bff/mall/cart/items/**` 主要只服务购物车页勾选、改数量、删除、批量删除
- 还不应被泛化成“商城任意页都在广泛复用的通用交易中台接口面”。

### 4.18 `orders/confirm | orders | orders/{orderNo}/pay | orders/{orderNo}` 当前也都有非常明确的页面 caller 面

继续把统一订单主链路压到页面级 caller 后，当前活跃接口面还能再收紧一层。

先看确认单：

- `confirmBffOrder()` 当前真实 caller 只有 3 个 checkout service：
  - `pkg-order/services/checkout.ts`
  - `pkg-hotel/services/checkout.ts`
  - `pkg-ticket/services/checkout.ts`

所以 `POST /api/bff/orders/confirm` 当前更准确的口径是：

- 它已经是真实统一确认单接口；
- 但当前只服务商城/酒店/票务 3 条 checkout 预确认链路；
- 还不是一个被“再来一单”“订单改签”“后台复核页”等更广动作复用的通用确认接口面。

再看创建单：

- `createBffOrder()` 当前真实 caller 只有 3 处：
  - `pkg-order/services/checkout.ts`
  - `pkg-hotel/services/checkout.ts`
  - `pkg-ticket/services/order-draft.ts`

所以 `POST /api/bff/orders` 当前也主要只服务：

- 商城下单
- 酒店下单
- 票务下单

当前还没有其它页面 caller 证明它已被更广的订单动作复用。

再看支付：

- `payBffOrder()` 当前真实 caller 只有 4 处：
  - `pkg-order/services/checkout.ts`
  - `pkg-hotel/services/checkout.ts`
  - `pkg-ticket/services/order-draft.ts`
  - `/pkg-order/pages/detail/index.tsx`

这说明 `POST /api/bff/orders/{orderNo}/pay` 当前真实承接的页面面是：

- 商城 checkout 提交后拉起支付
- 酒店 checkout 提交后拉起支付
- 票务下单后拉起支付
- 订单详情页待支付订单“继续支付”

所以这条路由当前不能再被笼统记成“所有支付页通用接口”，而应理解成“3 条 checkout 主支付链路 + 订单详情页重试支付”。

最后看订单详情：

- `fetchBffOrderDetail()` 当前真实 caller 只有 3 处：
  - `pkg-order/services/detail.ts`
  - `pkg-order/services/cancel.ts`
  - `/pkg-order/pages/detail/index.tsx` 通过 detail service 间接使用

更准确地说，直接 service caller 当前只有：

- 订单详情页详情读取
- 取消页读订单摘要做确认

所以 `GET /api/bff/orders/{orderNo}` 当前也不应被泛化成“订单域所有页面都在复用的详情接口”；它当前主要还是详情页和取消页这两个页面动作的事实源。

### 4.19 `crm/center | crm/profile` 当前也主要只服务会员首页和资料页动作，不是更广的会员域聚合接口面

会员域这组接口继续按 caller 面收紧后，当前活跃页面面也很明确。

先看会员首页：

- `fetchBffCrmCenter()` 当前真实 caller 只有 `pkg-member/services/index.ts -> fetchMemberHomeData()`
- `fetchMemberHomeData()` 当前真实 caller 只有 `/pkg-member/pages/index/index`

所以 `GET /api/bff/crm/center` 当前更准确的口径是：

- 它已经是真实会员首页聚合接口；
- 但当前主要只服务会员首页；
- 还不是一个被成长值详情、权益详情、资料页、收藏页等多处复用的广义“会员中心超级聚合接口”。

再看个人资料：

- `fetchBffCrmProfile()` 当前真实 caller 主要只有 `pkg-member/services/profile.ts`
- 这条 service 当前真实承接的页面动作只有两类：
  - `/pkg-member/pages/profile/index` 资料页读取
  - `/pkg-member/pages/legacy-bind/index` 绑定成功后的资料回拉

- `updateBffCrmProfile()` 当前真实 caller 也只有 `pkg-member/services/profile.ts -> updateMemberProfile()`
- `updateMemberProfile()` 当前真实 caller 只有资料页保存动作

所以 `GET/POST /api/bff/crm/profile` 当前更准确的统一口径是：

- 它已经是真实个人资料读写接口；
- 但当前主要只服务资料页读取/保存，以及老会员绑定后的资料同步；
- 还不是一个被更多会员子页广泛复用的通用 member aggregate 接口面。

### 4.20 `crm/addresses | member/coupons | coupon-packages | kcoin` 当前也都有明确的页面 caller 面

把地址、我的券、领券中心和 K 币兑换继续压到页面 caller 后，这组接口面还能再收紧一层。

先看地址：

- `fetchBffCrmAddresses()` 当前真实 caller 只有 `pkg-order/services/address.ts -> fetchAddressData()/refreshOrderAddresses()`
- `fetchAddressData()` 当前真实 page caller 有 3 处：
  - `/pkg-order/pages/address/index`
  - `/pkg-order/pages/address-edit/index`
  - `pkg-order/services/checkout.ts -> resolveCheckoutAddress()`，也就是商城 checkout 地址解析

所以 `GET /api/bff/crm/addresses` 当前更准确的口径是：

- 它已经是真实地址读接口；
- 但当前主要只服务地址页、地址编辑页和商城 checkout 地址解析；
- 还不是一个被更多会员页广泛复用的“通用地址簿接口面”。

地址写动作也同样很窄：

- `saveBffCrmAddress()` 当前只服务地址编辑页保存
- `setDefaultBffCrmAddress()` 当前只服务地址管理页设默认
- `deleteBffCrmAddress()` 当前只服务地址管理页删除

再看我的券和领券中心：

- `fetchBffMemberCoupons()` 当前真实 caller 只有 `pkg-member/services/coupons.ts -> fetchCouponsData()`
- `fetchCouponsData()` 当前真实 page caller 只有 `/pkg-member/pages/coupons/index`

所以 `GET /api/bff/member/coupons` 当前仍然只是“我的优惠券页”单点读接口，不是更广的会员资产总览接口。

- `fetchBffMemberCouponPackages()` 当前真实 caller 只有 `pkg-member/services/coupon-center.ts -> fetchMemberCouponCenterData()`
- `claimBffCoupon()` 当前真实 caller 只有 `pkg-member/services/coupon-center.ts -> claimMemberCoupon()`
- 这两条 service 当前真实 page caller 只有 `/pkg-member/pages/coupon-center/index`

所以：

- `GET /api/bff/member/coupon-packages`
- `POST /api/bff/promotion/coupons/claim`

当前也都还是领券中心页单点查询/领取动作，不应再泛化成更广的券运营接口面。

最后看 K 币兑换：

- `fetchBffKcoinBalance()` 当前真实 caller 只有 `pkg-member/services/exchange.ts -> fetchMemberExchangeDetailData()`
- `exchangeBffKcoin()` 当前真实 caller 只有 `pkg-member/services/exchange.ts -> submitMemberKcoinExchange()`
- 这两条 service 当前真实 page caller 只有 `/pkg-member/pages/exchange-detail/index`

而 `fetchBffCrmP1Exchanges()` 当前真实 page caller 则只有 `/pkg-member/pages/exchange/index`

所以这组接口当前更准确的统一口径是：

- `GET /api/bff/member/kcoin/balance`
- `POST /api/bff/member/kcoin/exchanges`

当前主要只服务兑换详情页读取余额和提交兑换；
`GET /api/bff/crm/entries/exchanges` 当前主要只服务兑换专区列表页；
它们还不是一个独立的 K 币钱包/流水/多页资产中心接口面。

### 4.21 `core/services` 剩余 export 里还有一批只是本地 helper，不属于新增后端接口面

继续把 `core/services` 里最后一批 export 压到真实 caller 后，可以再排掉一层“前端还有很多 service export，所以后端可能还有隐含接口面”的误判。

先看本地订单 helper：

- `local-order.ts` 当前对外真正还在被页面链路使用的只有两组：
  - `getLocalOrder()` 只被 `pkg-order/services/aftersale-context.ts` 用来恢复售后上下文
  - `createLocalOrderId()/createLocalOrderTime()` 只被 `pkg-ticket/services/order-draft.ts` 用来生成门票草稿本地编号和时间
- `listLocalOrders()/saveLocalOrder()/updateLocalOrder()` 当前没有页面或其他 service 的外部 caller

所以 `local-order.ts` 当前更准确的口径是：

- 它只是本地缓存/草稿态 helper；
- 不是额外的小程序 BFF 接口面；
- 也不应该再被泛化成“整个订单域仍依赖本地订单闭环”。

再看商城结算草稿：

- `createMallCheckoutDraft()` 当前只被商城购物车页和商品详情页拿来创建本地 checkout draft
- `getMallCheckoutDraft()/getMallCheckoutSelectedAddressId()/setMallCheckoutSelectedAddressId()/validateMallCheckoutDelivery()` 当前只被商城 checkout 和地址选择页使用

所以 `mall-checkout-draft.ts` 当前也只是：

- 商城本地下单草稿与配送校验 helper；
- 不是新增后端接口；
- 不应和真实 `/api/bff/mall/**` 路由混算成一组接口面。

再看广告内容映射 helper：

- `findMiniProgramSlotAds()/resolveMiniProgramAdImage()/resolveMiniProgramAdTitle()/resolveMiniProgramAdDescription()` 当前主要只被首页和票务内容 service（`schedule/park-list/activity/park-detail`）使用
- `hasMiniProgramSlotAds()` 当前没有 caller

所以这组 export 当前更准确的口径是：

- 它们只是 `mini-program-ad` 真实读接口上的前端内容映射 helper；
- 不是新增 BFF 路由；
- 也不代表广告域还有额外未落账的后台接口面。

再看登录守卫 helper：

- `silentLogin()` 当前只在 `app.tsx` 启动时静默 bootstrap session
- `ensureLogin()/promptLogin()/runAfterLogin()/withLoginGuard()` 当前只被 `use-page-runtime` 和导航/页面登录门禁使用
- `refreshMember()/syncMemberStatus()` 当前只用于维护会员会话状态和资料同步

所以 `auth.ts` 里这批 export 当前更准确的口径是：

- 它们是围绕既有 `mini-program/login/member-status/phone-authorize` 接口的前端登录守卫编排；
- 不是新的后端接口要求；
- 不应再被当成额外活跃 API 面。

最后看票务凭证 helper：

- `getBffTicketVoucherText()/isBffTicketVoucherReady()` 当前只被订单详情 service 用来归一票码字段
- `isBffTicketOrderIssued()` 当前只被门票 checkout 支付成功后的出票轮询使用

所以 `bff-order-api.ts` 里这组 export 当前也只是：

- 票务订单/票码状态归一化 helper；
- 不是额外 order BFF 路由；
- 不构成新的 backend gap 面。

### 4.22 机械比对剩余未落账 export 后，`entries/coupons` 与低层 cart helper 也都只是单点 caller 或本地工具

把 `src/core/services` 的导出函数和当前 gap 文档做名字级对照后，剩下没单独落账的主要还有 4 组，需要统一归位。

先看 `crm/entries/coupons`：

- `fetchBffCrmP1Coupons()` 当前真实 caller 只有 `pkg-member/services/coupon-center.ts -> fetchMemberCouponCenterData()`
- 它当前只服务 `/pkg-member/pages/coupon-center/index` 里的 `K币兑换` tab
- 它不是“我的券”数据源，也不是领券中心推荐券包的来源

所以 `GET /api/bff/crm/entries/coupons` 当前更准确的口径是：

- 它只是领券中心 `K币兑换` tab 的单点入口源；
- 不是更广义的券资产列表接口；
- 也进一步印证了当前 `coupon-center` 仍在把 `COUPON + pointsCost` 临时当成兑换入口消费。

再看低层购物车动作 helper：

- `addBffMallCartItem()/updateBffMallCartItem()/deleteBffMallCartItem()` 当前真实 caller 都只有 `pkg-mall/services/cart.ts`
- 页面不会直接调用这 3 个 BFF helper，而是统一走：
  - `addMallCartItem()`
  - `updateMallCartItem()/updateMallCartCheckedItems()`
  - `deleteMallCartItem()/deleteMallCartItems()`

所以这 3 个 export 当前也应归类为：

- `mall/cart/**` 路由在前端 service 层的低层封装；
- 不是额外新增的页面接口面；
- 页面真实 caller 仍以商城首页、分类页、商品列表页、商品详情页和购物车页那组上层 action 为准。

再看登录态工具：

- `isLoggedIn()` 和 `getMemberStatus()` 当前都只在 `core/services/auth.ts` 内部围绕会员状态同步和登录判断复用
- `requireLogin()` 当前真实 caller 也只落在：
  - `core/utils/navigation.ts`
  - `core/components/AuthAction/index.tsx`
  - `core/services/auth.ts` 自身的 `withLoginGuard()`

所以这组 export 当前更准确的口径是：

- 它们只是前端登录态守卫/门禁工具；
- 不是新的后端接口要求；
- 不应再和 `mini-program/login`、`member-status` 这些真实 BFF 路由混算成新的接口面。

最后看 mock 工具：

- `cloneMockData()` 与 `withServiceFallback()` 当前都只停留在 `core/services/mock.ts` 本地工具层
- 它们本质上只是：
  - 克隆本地 mock 数据
  - 后端失败时回退本地静态值

所以这组 export 当前也只是：

- 本地 mock/runtime fallback 工具；
- 不是任何后端接口；
- 只说明某些页面仍保留 fallback 设计，不代表又出现了新的 backend route gap。

### 4.23 再往 `pkg-*/services` 聚合层压一层后，剩余 export 大多也是单页聚合函数或本地 draft/model/helper

继续把 `pkg-*/services/*.ts` 的导出函数和当前文档做机械对照后，还能再排掉一层“前端 service 文件里函数很多，所以后端接口面可能还没记全”的误判。

先看一组已经接了真实后端、但当前只服务单页的聚合函数：

- 酒店：
  - `fetchHotelHomeData()` 当前只服务 `/pkg-hotel/pages/index/index`
  - `fetchRoomDetailData()` 当前只服务 `/pkg-hotel/pages/room-detail/index`
  - `submitHotelCheckoutOrder()` 当前只服务 `/pkg-hotel/pages/checkout/index`
- 商城：
  - `fetchCategoryData()` 当前只服务 `/pkg-mall/pages/category/index`
  - `fetchRecommendData()` 当前只服务 `/pkg-mall/pages/recommend/index`
  - `fetchGiftSelectData()` 当前只服务 `/pkg-mall/pages/gift-select/index`
  - `fetchFavoritesData()` 当前只服务 `/pkg-mall/pages/favorites/index`
- 会员：
  - `fetchMemberExchangeListData()` 当前只服务 `/pkg-member/pages/exchange/index`
  - `fetchMemberProfileData()` 和 `uploadMemberAvatarImage()` 当前只服务 `/pkg-member/pages/profile/index`
- 订单：
  - `fetchCancelData()/submitOrderCancel()` 当前只服务 `/pkg-order/pages/cancel/index`
  - `fetchDetailData()` 当前只服务 `/pkg-order/pages/detail/index`
  - `fetchReviewCreateData()` 当前只服务 `/pkg-order/pages/review-create/index`
  - `fetchReviewListData()` 当前只服务 `/pkg-order/pages/review-list/index`
  - `fetchLogisticsData()` 当前只服务 `/pkg-order/pages/logistics/index`
- 票务内容/交易：
  - `fetchTicketBookingData()` 当前只服务 `/pkg-ticket/pages/ticket-booking/index`
  - `fetchParkListData()` 当前只服务 `/pkg-ticket/pages/park-list/index`
  - `fetchParkDetailData()` 当前只服务 `/pkg-ticket/pages/park-detail/index`
  - `fetchActivityListData()/fetchActivityDetailData()` 当前只服务票务活动列表/详情页
  - `fetchScheduleData()` 当前只服务 `/pkg-ticket/pages/schedule/index`
  - `fetchParkGuideData()` 当前只服务 `/pkg-ticket/pages/park-guide/index`

所以这组 `pkg-*/services` export 当前更准确的统一口径是：

- 它们大多只是“页面级聚合 service”；
- 真正对应的后台接口面，前面已经在 `/api/bff/**` 维度记过；
- 不应再把这些聚合函数本身额外算成新的 backend contract 面。

再看本地 draft/model/adapter helper：

- 酒店：
  - `formatHotelDateKey()/addHotelDays()/createDefaultHotelStayRange()/createDefaultHotelOccupancy()/summarizeHotelOccupancy()/serializeHotelOccupancy()/parseHotelOccupancy()/formatHotelStayDateText()`
  - `createHotelOrderDraft()/ensureHotelOrderDraft()/updateHotelOrderDraft()/resolveHotelDraftAmount()`
- 商城：
  - `toMallProductSummary()/toMallCategoryItem()/toMallPromoCard()/toMallProductDetailData()` 这组 `bff-adapter` 映射函数
  - `normalizeMallSearchKeyword()/readMallSearchHistory()/saveMallSearchKeyword()/clearMallSearchHistory()` 这组搜索本地辅助函数
- 票务：
  - `buildTicketUnifiedOrderRequest()/createTicketOrderTravelers()/createTicketOrderDraft()/getTicketOrderDraft()/updateTicketOrderDraft()/submitTicketOrderDraft()`
- 订单地址：
  - `formatOrderAddress()` 以及围绕地址页读写包装的 `saveOrderAddress()/setDefaultOrderAddress()/deleteOrderAddress()`

所以这组 export 当前也应归类为：

- 前端本地 model/draft/adapter 层；
- 或者页面级 service 对真实 BFF 的再包装；
- 不是新增后端接口面。

最后看当前明确不纳入本轮 gap 的范围外 export：

- `pkg-dining/services/fetchCheckoutData()/fetchMerchantDetailData()` 仍属于餐饮未开域占位
- `pkg-member/services/share*.ts`、`withdraw*.ts` 仍属于你已明确排除的分销模块

所以它们当前更准确的口径是：

- 不是本轮要继续追的 backend gap；
- 只需在范围说明里继续保持“餐饮未开域 / 分销模块排除”即可。

### 4.24 剩余零散函数名再压一层后，主要只剩 mock 单页 service 或本地状态 helper

继续把上一步机械比对后残留的零散函数名拉平，当前还能收掉 4 组容易漏记的点。

先看成长值：

- `fetchMemberGrowthData()` 当前真实 caller 只有：
  - `/pkg-member/pages/member-growth/index`
  - `/pkg-member/pages/member-growth-detail/index`
- 但它当前实现仍然是 `resolveMockData(memberGrowthData)`，不是调用任何真实 BFF 路由

所以 `fetchMemberGrowthData()` 当前更准确的口径是：

- 它只是成长值两页共用的本地 mock 聚合 service；
- 进一步印证“成长值页缺专用真实出口”的结论；
- 不是一个已接通的 backend contract 面。

再看售后 4 条单页 service：

- `fetchAftersaleTypeData()`
- `fetchAftersaleApplyData()`
- `fetchAftersaleListData()`
- `fetchAftersaleProgressData()`

它们当前都各自只服务对应的 `aftersale-*` 页面，而且实现仍然是：

- 基于 `resolveAftersaleOrder(...)`
- 拼本地 `serviceNo/reasons/types/progress`
- 最后走 `resolveMockData(...)`

所以这组函数当前更准确的统一口径是：

- 它们不是“已经接了真实后端，只差页面细节”；
- 而是售后分包当前仍然停留在本地 mock 单页 service；
- 也再次证明 `orders/{orderNo}/refunds` 的存在不等于 `aftersale-*` 已闭环。

再看商城分类/搜索/收藏这组零散函数：

- `fetchCategoryListData()` 当前只服务 `/pkg-mall/pages/category-list/index`，本质上是 `mall/categories` 的单页聚合包装
- `getMallSearchData()` 当前只给搜索页首屏吐本地 `placeholder/hotKeywords/products=[]`
- `writeMallSearchHistory()` 当前也只是搜索页本地历史写入 helper
- `addMallFavoriteItem()` 当前只在购物车页和商品详情页把商品写入本地 `mallFavorites`

所以这组函数当前更准确的口径是：

- `fetchCategoryListData()` 是分类列表页单点聚合 service；
- `getMallSearchData()/writeMallSearchHistory()` 只是搜索本地态 helper；
- `addMallFavoriteItem()` 只是本地收藏写入 helper；
- 它们都不构成新的 backend gap 面。

最后看剩下两个本地包装：

- `getOrderAddress()` 当前只是地址缓存列表上的本地读取 helper，没有页面直接 caller
- `submitOrderCheckoutOrder()` 当前只服务 `/pkg-order/pages/checkout/index`，它只是商城 checkout 页里“create order + pay”这条真实链路的页面级包装函数

所以这两条当前也应归位为：

- 一个是本地地址缓存读取 helper；
- 一个是商城 checkout 单页动作包装；
- 都不应再被误记成新的后台接口面。

### 4.25 机械扫描收尾后，剩余未点名函数已经收敛到少量内部 helper 和已排除模块

在 `core/services` 全量扫平后，再对 `pkg-*/services` 做一轮函数名级机械复核，当前还没被逐个点名的只剩两类：

第一类是少量内部 helper：

- `getHotelOrderDraft()` 当前只在 `pkg-hotel/services/order-draft.ts` 内部被 `ensureHotelOrderDraft()` 复用，用来读本地酒店草稿
- `toMallSkuVariants()`、`toGiftText()` 当前都只在 `pkg-mall/services/bff-adapter.ts` 内部/相邻聚合层被用来做商城字段映射
- `isMallProductMatched()`、`filterMallProductsByKeyword()` 当前只属于搜索本地过滤 helper，后者甚至已经没有外部 caller
- `buildLoginProfileFromMemberProfile()` 当前只在 `pkg-member/services/profile.ts` 内部用来把资料页结果同步回 `rootStore.member`

所以这组函数当前更准确的口径是：

- 它们都只是前端内部 helper；
- 不对应新增 BFF 路由；
- 也不会再改变当前 backend gap 结论。

第二类是你已经明确排除的分销模块：

- `fetchShareData()`
- `fetchShareIncomeData()`
- `fetchShareInviteData()`
- `fetchShareRuleData()`
- `fetchWithdrawData()`
- `fetchWithdrawRecordsData()`

所以到这一步，`pkg-*/services` 剩余未点名函数的最终口径已经可以收敛成：

- 真正仍需要继续追的，还是前面已经落账的 growth / park-guide / favorites / aftersale / logistics / review / coupon runtime / mall real sample 这些实质 gap；
- 机械扫描残余本身，已经不再提供新的 backend 缺口信息。

### 8.4 入口级派单矩阵

除了 service 文件本身，首页和会员中心入口的当前行为也已经能说明哪些能力应继续派单，哪些只是明确延后。

| 入口页面 | 入口动作/路由 | 当前行为 | 对应页面或能力 | 结论 |
| --- | --- | --- | --- | --- |
| `/pages/home/index` | 会员卡等级区点击 | 直接跳 `/pkg-member/pages/member-growth/index` | 成长值页 | 首页当前也已暴露真实成长值入口，不能只盯会员中心页 |
| `/pages/home/index` | 会员卡卡券区点击 | 直接跳 `/pkg-member/pages/coupons/index` | 我的优惠券 | 首页当前也已暴露真实券入口，不属于剩余 mock 清单 |
| `/pages/home/index` | 节目单卡片、热玩/活动/推荐/玩乐区广告位点击 | 优先走 `adClick(...)`，根据 `jumpType/jumpPath/jumpCustomValue/richText` 承接真实广告跳转 | 票务内容页、活动详情、外部跳转或富文本内容 | 这些入口当前主要是“广告配置驱动入口”，不是静态 hardcode 业务按钮，应按 `mini-program-ad` 真实内容链路理解 |
| `/pkg-member/pages/index/index` | `shareDeferred` | 服务项标记 `disabled: true`，点击后 toast | 分享收益相关页 | 明确延后，当前不是后端漏接接口 |
| `/pkg-member/pages/index/index` | `withdrawDeferred` | 服务项标记 `disabled: true`，点击后 toast | 提现相关页 | 明确延后，当前不是后端漏接接口 |
| `/pkg-member/pages/index/index` | `memberGrowth` | 正常跳 `/pkg-member/pages/member-growth/index` | 成长值页 | 已上线真实入口，仍应继续算 gap 收口范围 |
| `/pkg-member/pages/index/index` | `coupons/orders/address` | 正常跳真实页面 | 券、订单、地址 | 已接入真实后端能力，不在剩余 gap 清单里 |

这张矩阵对应的额外结论是：

- 当前没有再发现新的“入口点了就进一个未被记录的 mock 业务页”。
- `/pages/home/index` 虽然 `handleHomeAction()` 里还保留了 `map/shareIncome/deferred` 分支，但当前 `mapAdToShortcutEntry()/mapAdToSectionCard()/mapAdToPlayCategory()` 并不会产出这些 `action` 值；首页当前真实入口主要是会员卡静态入口和 `mini-program-ad` 广告配置入口，不应再把这些兼容分支误记成已暴露业务入口。
- `pkg-member/pages/index/index` 虽然 `resolveSectionRoute()` 里还保留了 `parkGuide/ticketBooking` 分支，但 `fetchMemberHomeData()` 当前只真实产出 `memberGrowth` 和 `share/withdrawDeferred`，并不会生成这两个入口；因此此前把会员首页算成 `parkGuide/ticketBooking` 已暴露入口的结论需要回收。
- 真正还需要继续派单的入口，仍然集中在：
  - 园区导览（主要来自票务导览页本身，而不是当前首页/会员首页静态入口）
  - 成长值
  - 售后/物流/评价相关链路
- 明确被前端标成 `disabled` 或直接 toast 的分享/提现，不应再误归类为“只差后端接口没补”。

### 8.5 页面级派单总表

把上面的 gap 再压到“谁现在就要动、动什么、什么前提不满足不能假装闭环”这一层，避免后续继续用口头描述派单。

| 页面/入口 | 当前证据 | 军令部后端要做 | 前端要做 | 产品/业务要定 | 建议优先级 |
| --- | --- | --- | --- | --- | --- |
| `/pkg-order/pages/aftersale-list` `/aftersale-type` `/aftersale-apply` `/aftersale-progress` | 4 个 service 都还是 `resolveMockData(...)`；`aftersale-progress` 还优先吃 `local-order` | 新增 member 侧售后列表、可选类型、售后提交、售后进度 BFF；复用 `park_order`、`admin_order_aftersale`、时间线数据 | 补 `orderNo/aftersaleNo/serviceNo` 路由参数；去掉本地拼 `serviceNo` 假逻辑 | 售后类型、可退款口径、售后状态文案是否沿用管理端 | P0 |
| `/pkg-order/pages/logistics/index` | `pkg-order/services/logistics.ts` 纯 mock，service 不接任何入参 | 新增 member 侧物流详情；若保留按钮，再补 `confirm-receive` 状态流转 | 把 `orderNo` 传入 service；在后端未补流转前隐藏或置灰“确认收货” | 是否真的开放会员侧确认收货，而不是只读轨迹 | P0 |
| `/pkg-order/pages/review-create/index` | `review-create.ts` 纯 mock；图片选择已接微信，但评价提交未接真实接口 | 新增 `review-meta` 和提交评价接口；图片继续复用 `/api/bff/files/images` | 补 `orderNo/itemId`；上传图片后传回真实图片 URL，不再只存本地临时路径 | 评价标签、匿名评价、字数上限是否以当前页面为准 | P0 |
| `/pkg-order/pages/review-list/index` | `review-list.ts` 纯 mock；商城详情跳转时没带 `spuId/itemId` | 新增商品评价列表接口，支持筛选和分页 | 从商品详情带 `spuId/itemId`；不要再按本地 mock filter 截断 | 商品评价筛选项是否固定为当前 3 档，还是后台可配 | P0 |
| `/pkg-member/pages/member-growth/index` `/member-growth-detail/index` | `member-growth.ts` 纯 mock；首页真实吃 `backgroundImageSrc/avatarImageSrc/member/levels/levelRuleIntro`，明细页真实吃 `growthRuleSections/growthRecords` | 在 `/api/bff/crm/profile`、`/center` 基础上补成长值聚合和流水接口 | 从真实接口渲染 `levelRuleIntro/growthRuleSections/growthRecords`，不再依赖本地结构常量 | 成长值规则文案是否由 CRM 配置驱动 | P1 |
| `/pkg-ticket/pages/park-guide/index` | `park-guide.ts` 纯 mock；页面真实只吃 `title/imageSrc/sections[]`，且当前不是登录页 | 补一层极简 BFF 或 CMS 适配，把 `title/imageSrc/sections[]` 吐给小程序；若直接复用现有 CMS BFF，还要先解决公开/登录边界 | 对齐字段名，避免继续吃固定 mock 图和固定文案 | 是否要求登录、是否由 CMS 运营配置维护 | P1 |
| `/pkg-mall/pages/favorites/index` | `favorites.ts` 只读本地收藏；页面登录，但实际数据仍落 `MINI_STORAGE_KEYS.mallFavorites` | 若要跨设备同步，则新增收藏列表/增删接口，并把 `favoriteCount` 摘要和收藏明细统一到同一后端源；若不要同步，后端不做 | 根据最终口径决定保留本地态还是切真实接口 | 收藏是否要求登录态同步、换设备可见 | P1（条件成立时） |
| `/pkg-order/pages/checkout/index` 及票务/酒店/商城支付拉起 | 无真实 `paymentParams` 时仍会走本地确认弹窗假闭环 | 打通真实支付参数返回、失败/取消回查、支付后订单状态刷新 | 收到 `paymentParams` 才调起支付；无参时不要再走本地成功态 | 票务/商城/酒店支付场景是否共用当前支付页交互 | P0 |
| `/pkg-dining/pages/*` | `BaseEmpty` + mock service，占位为主 | 暂不建议按当前轮次补 BFF | 保持占位页即可 | 是否正式立项餐饮小程序域 | P2 |
| `/pkg-member/pages/share*` `/withdraw*` | 首页和会员中心已明确 toast/disabled，且业务已明确按分销模块忽略 | 本轮不补 BFF | 保持 disabled/toast，不要伪装成待接接口页 | 如未来重开，再单独确认是否进入分销域开发 | 排除项 |

这张表对应的执行顺序可以直接定成：

1. 军令部先打 `售后 -> 物流 -> 评价 -> 支付真实参数 -> 成长值 -> 园区导览`
2. 前端并行补 `orderNo/itemId/spuId/aftersaleNo` 等对象标识传递
3. 产品/业务单独给出 `收藏是否跨设备同步`、`园区导览是否登录可见`、`餐饮是否本期开放` 三个口径

### 8.6 模块级实现落点

上面的页面级派单再往下落一层，当前后端源码里哪些能力已经存在，哪些只是“看起来接近但不能直接拿来顶”。

| gap | 当前可复用能力 | 当前不能直接顶上的原因 | 真正建议落点 |
| --- | --- | --- | --- |
| 售后 | `OrderAdminRepository.aftersales(...)`、`auditAftersale(...)`、`timeline(...)` 已经能读 `admin_order_aftersale` 和进度日志；管理端入口在 `OrderAdminController` | 当前小程序 BFF `BffOrderController` 只暴露 `pay/cancel/refunds/detail/list`，没有 member 侧售后列表/提交/进度接口；管理端审核接口不能直接给会员自己调用 | `hellokitty-park-order-service` 新增 member 侧售后读写接口，`hellokitty-park-bff-service` 的 `BffOrderController` 或独立订单子 controller 做代理和字段适配 |
| 物流 | `OrderAdminRepository.logistics(...)`、`updateLogistics(...)`、`timeline(...)` 已有物流列表、轨迹和状态更新基础 | 当前只有管理端物流处理接口；会员侧没有 `GET logistics` 也没有 `confirm-receive` 流转，直接复用管理端更新会把运营写接口暴露给会员 | `order-service` 新增 member 侧物流详情/确认收货接口，BFF 只做代理；若短期不补流转，前端先去掉本地“确认收货成功” |
| 评价 | `OrderAdminRepository.reviews(...)`、`updateReview(...)` 已有审核视角评价数据 | 这是审核模型，不是商品评价列表和会员提交模型；当前 BFF/`order-service` 没有 `review-meta`、`商品评价列表`、`会员提交评价` | `order-service` 增加评价提交和订单评价元数据；商城商品评价列表可放 `mall-service` 或 `order-service`，再由 BFF 聚合 |
| 支付真实参数 | `BffOrderController.prepayRequest(...)` 已把 `sceneType` 带给 pay-service；`PayService.prepay(...)` 会回填 `PrepayResponse.paymentParams`；`PayProperties.resolveWechat(...)` 已支持分场景商户号 | 当前问题不是路由缺失，而是配置不完整时前端还保留本地确认弹窗假闭环 | 后端继续走现有 `BffOrderController`/`BffPayController`/`PayService` 链路；真正要补的是支付配置和前端“无 `paymentParams` 即失败”收口 |
| 成长值 | `BffCrmController.profile/center` 已经透出 `avatarUrl/growthValue/nextLevel*/favoriteCount` 和 `levels`；`CrmMemberRepository.withLevelInfo(...)` 会算当前等级和下一等级；`MemberAdminService.growthRecords(...)` 和 member 侧 `admin_member_growth_record` 读链路都已存在 | 现有 BFF 只提供 profile/center，没有小程序页实际在用的 `levelRuleIntro/growthRuleSections/growthRecords` 出口；`member-growth.ts` 仍整体 `resolveMockData(...)` | 优先在 `member-service` 增 member 侧 growth aggregate/records 读接口，再由 `BffCrmController` 暴露 `/api/bff/crm/growth`、`/api/bff/crm/growth/records` |
| 园区导览 | `BffCmsController.resources(...)`、`BffPurchaseController.resources(...)` 已能读 `adminConfigClient.activeCmsResources(...)`；`AdminLegacyPlatformController` 已把 `parkGuide` 纳入兼容内容类型 | 现有 CMS 资源返回的是 `CmsResourceSlotView(slotName/imageUrl/linkType/linkTarget...)` 资源位模型，不是页面直接要的 `title/imageSrc/sections[]`；而且 `/api/bff/cms/resources`、`/api/bff/purchase/resources` 当前也不在 `publicPaths` 里，直接复用会把现在的公开导览页变成登录态接口 | 最薄的实现是在 `bff-service` 增一个公开的 park-guide 适配读接口，底层复用 CMS 资源/兼容内容，不新建表 |
| 收藏 | `CrmMemberProfileView` / `BffCrmMemberProfileView` 只暴露 `favoriteCount` 摘要；前端收藏动作实际只写 `MINI_STORAGE_KEYS.mallFavorites` | 当前没有任何收藏列表、增删收藏、跨设备同步接口；只有摘要数字，而且本地收藏动作不会回写后端摘要，不构成真正收藏页闭环 | 只有在业务确认要跨设备同步，或要求 `favoriteCount` 与收藏页联动时，才在 member/mall 侧新增收藏实体和 BFF 接口；否则应从 backend gap 范围排除 |

对应的直接派窗建议也可以定死：

1. `order-service + bff-service`：售后、物流、评价
2. `pay-service + bff-service + 前端`：支付真实参数闭环
3. `member-service + bff-service`：成长值
4. `bff-service + admin-config CMS 资源复用`：园区导览
5. `member/mall + bff-service`：收藏（仅在业务确认跨设备同步时）

### 9. 当前最值得先打的军令

如果从“全量剩余真实 gap”而不是“只看页面补路由”来排一轮 P0，当前更准确的顺序是：

1. 券运行态：
   - 这是当前最直接影响运营发券、小程序领券/可用券和模板规则真实性的一组问题；
   - 也是最容易因为“接口 200 了”被误判成已经闭环的一组问题。
2. 商城真实样本和支付参数：
   - 这条线当前不是缺后端路由，而是缺真实商品、SKU、库存、渠道和支付商户配置样本；
   - 不先拿真实样本跑通，商城主交易就仍然停留在空态兼容层。
3. 售后、物流、评价：
   - 这组才是当前仍然真实缺小程序 BFF 的页面级编码缺口；
   - 其中物流的“确认收货本地成功态”和售后的整页 mock 风险最高。
4. 票务后台一致性证据：
   - 当前不是补接口，而是拿真实已核销订单把后台票码实例、核销流水和履约事实对齐；
   - 这是票务闭环验收最后不能跳过的证据层。
5. 成长值、园区导览、条件性收藏：
   - 都属于 P1；
   - 页面已经上线或产品口径未定，不该继续长期吃 mock，但优先级低于前 4 组。

如果只看“军令部现在就要写代码”的顺序，再回到页面级派单，则仍建议按：

1. 售后
2. 物流
3. 评价
4. 成长值
5. 园区导览
6. 收藏（仅在业务明确要求跨设备同步时）

## 当前仍然真实存在的 gap

先把这一轮全量机械扫描后的结论压成一句话：

- 剩余未点名 export 已经只收敛到前端内部 helper、单页聚合函数和你已明确排除的分销模块；
- 机械扫描本身已经不再提供新的 backend 路由缺口信息；
- 当前真正仍要继续追的，只剩下面 4 类真实 gap。

### 0. 机械扫描收口后的最小真实 gap 清单

1. 后台运行态和同源数据 gap
   - 发券执行 500
   - 历史 CRM 券不可见
   - 券模板同源字段丢失或被收窄
   - 领券中心“券包”仍是单券伪装

2. 页面级真实后端缺口
   - 售后
   - 物流
   - 评价
   - 成长值
   - 园区导览
   - 收藏（仅在业务要求登录态跨设备同步时）

3. 真实样本、配置或一致性证据 gap
   - 商城真实商品/购物车/确认单/创建单/支付参数样本
   - 票务后台票码实例、核销流水、履约视图的一致性证据

4. 范围外或已明确排除项
   - 餐饮：仍是未开域占位，不按当前轮次补 BFF
   - 分享/提现：已按分销模块口径排除
   - 搜索热词/联想/历史：属于搜索配套能力，不是当前主交易路由 gap

### 1. 券链路运行态仍未闭环

截至本次复核，真正未收口的是运行态和业务数据，不是 BFF 路由：

- `GET /api/admin-config/members/profiles/lookup` 运行态仍有 500 记录
- `POST /api/admin-config/marketing/member-coupon-assets/{memberNo}/grant` 运行态仍有 500 记录
- `PATCH /api/admin-config/marketing/issue-tasks/{id}/operation` 运行态仍有 500 记录
- 历史 CRM 券 `CP1781194544162039A54BA` 仍未在 `GET /api/bff/member/coupons` 与 `GET /api/bff/promotion/coupons/available` 中读到

所以当前 P0 不是补新 BFF 接口，而是把后台发券执行、券模板 `target_ids`、券资产入表和小程序可见性跑通。

#### 券链路的实际服务断点

把这条链路拆到当前源码模块，断点已经比较清楚：

1. `GET /api/admin-config/members/profiles/lookup`
   - 当前只在 `admin-config` 内部流转：`MemberAdminController.lookupProfile -> MemberAdminService.lookupProfile -> MemberAdminRepository.lookupProfile -> MemberAdminMapper.findProfileRowForLookup`
   - 这条接口没有跨 `member-service` / `promotion-service` / `bff-service`
   - 所以这里如果继续报 500，优先该查的是 `admin-config` 会员查询 SQL、映射和 `ProfileLookupView` 组装，不是去查小程序 BFF
   - 另外有一个已经能从源码直接确认的契约缺口：接口签名收了 `phoneCountryCode`，但 `MemberAdminRepository.lookupProfile` 到 `MemberAdminMapper.findProfileRowForLookup` 的 SQL 只按 `p.phone = #{phone}` 匹配，没有带 `phone_country_code` 条件；这不会直接解释 500，但会导致跨区号同号号码的查重/补录命中口径不严谨

2. `POST /api/admin-config/marketing/member-coupon-assets/{memberNo}/grant`
   - 当前会走 `MarketingAdminRepository.grantMemberCouponAsset`
   - 真实写入链路是：
     - `findMemberProfileByMemberNo` 找会员
     - `upsertCrmIssueTask` 写 CRM 发券任务
     - `issueCouponInstances` 写 `admin-config` 侧会员券实例、收件人和发券流水
     - `syncPromotionMemberCoupon` 再把同一 `couponNo` 同步到 `promotion` 同源券资产
   - 这里最关键的边界是：`syncPromotionMemberCoupon` 依赖会员档案上的 `externalUserId`；如果 `externalUserId` 为空，会直接跳过 `promotion` 同源券资产同步
   - 这意味着一种很容易误判的情况：管理端发券“看起来成功”，`admin-config` 侧也有券实例，但小程序 `GET /api/bff/member/coupons` 仍然读不到，因为 `promotion` 侧没有按当前登录用户写入同源券资产

3. `PATCH /api/admin-config/marketing/issue-tasks/{id}/operation`
   - 当前核心入口是 `MarketingAdminRepository.operateIssueTask`
   - 如果操作是 `execute/retry`，会进入 `executeIssueTask`
   - 这里有两条完全不同的分支：
     - `SINGLE` 或小批量：同步走 `resolveMembersForPhones -> issueCouponInstances`
     - `IMPORT/SEGMENT` 或超出小批量阈值：只会把任务置为 `READY`，并写 shard / flow log，等待异步 worker
   - 所以这条接口的 gap 不只是“执行发券报错”，还包括“worker 是否存在、READY 任务是否真的被消费”
   - 按当前仓库源码再向下追：`hellokitty-park-xxl-job-service` 现有 `@XxlJob` 只有节假日和深大库存同步；全仓没有看到消费 `crm_coupon_issue_task` / `crm_coupon_issue_shard` / `crm_coupon_issue_recipient` 的 `@XxlJob`、`@Scheduled` 或专门 worker 实现
   - 这意味着现在即使接口把任务置成 `READY`，代码侧也没有现成 consumer 证据去证明这些任务会在 UAT 自动跑完；除非环境里另有外部 worker，否则 `READY` 本身还不是闭环

4. 小程序券可见性
   - `GET /api/bff/member/coupons` 由 `BffMemberCouponController` 把当前 JWT 的 `externalUserId` 传给 `promotion.memberCoupons`
   - `promotion.memberCoupons` / `promotion.availableCoupons` 最终都走 `PromotionMemberCouponMapper`
   - `member/coupons` 查的是当前 `userId + sceneType/status`
   - `coupons/available` 还会额外叠加 `orderAmountCent + itemIds/skuIds -> targetIds + 日期`
   - 继续往下看同源表桥接，当前代码只发现 2 类“写入 `promotion_member_coupon`”路径：
     - `admin-config` 的即时发券/券包赠送，在 `issueCouponInstances -> syncPromotionMemberCoupon -> upsertPromotionMemberCoupon`
     - `member-service` 的 K 币兑换，在 `CrmMemberRepository.syncPromotionMemberCoupon`
   - 当前源码没有看到把既有 `crm_member_coupon_instance` 全量回填到 `promotion_member_coupon` 的迁移、启动补偿、`@Scheduled` 或 `@XxlJob`
   - 而且后台单券延期/冻结/退款返还这类运营动作，当前只是 `updatePromotionMemberCouponOperation` 按 `coupon_no` 执行 `UPDATE`，`operateCouponInstance` 也没有校验这一步是否真的命中了 `promotion_member_coupon`
   - 这意味着一个更具体的历史 gap：如果某张历史 CRM 券只存在于 `crm_member_coupon_instance`，但从未走过 2026-06-17 之后的新同源写入路径，也没有现成回填任务补进 `promotion_member_coupon`，那么它在管理端可见、在小程序 `member/coupons` / `available` 仍然不可见是符合当前源码现状的
   - 同时还有一个模板侧代码缺口：`admin-config` 保存券模板时会走 `syncPromotionCouponTemplate -> upsertPromotionCouponTemplate`，但当前只同步 `target_scope`，没有把 `promotion_coupon_template.target_ids` 写进去
   - 而 `promotion` 的 `selectAvailableCoupons` 对 `ITEM/SKU` 券的过滤条件是：只要 `target_ids IS NULL` 或 `target_ids = []` 就直接放行
   - 这意味着另一类容易误判的现象：即使小程序已经正确传了 `itemIds/skuIds`，如果后台券模板同源到 `promotion_coupon_template` 时把 `target_ids` 丢了，目标商品券会被错误放宽成“像整单券一样可用”
   - 还有一个更隐蔽的模板同源缺口：`applicableBusinessTypes/applicableSceneTypes` 在后台 payload 里是列表，但 `syncPromotionCouponTemplate` 当前只取 `firstListText(...)` 的第一项，再经 `crmSceneTypeForWrite(...)` 落成单个 `scene_type`
   - 而 `promotion` 的 `member/coupons`、`available` 都按 `mc.scene_type = #{sceneType} OR mc.scene_type = 'ALL' OR ct.scene_type = 'ALL'` 做单值过滤
   - 这意味着如果后台模板真实配置的是多业态适用，promotion 同源表现在也只会保留首项场景；结果就是券在后台看起来“多业态可用”，但小程序在非首项场景下可能直接读不到或不可用
   - 另有一条明确但次一级的契约缺口：`hkp-admin` 模板表单已经支持 `discountRate/discountUpperAmount`，可创建“折扣券”；但 `admin-config -> promotion_coupon_template` 当前 `upsertPromotionCouponTemplate` 根本不写 `discount_percent/max_discount_cent`
   - 同时 `promotion` 返回给小程序的 `PromotionCouponAssetView/BffCouponAssetView/BffCouponTemplateView` 也只暴露 `couponType + discountAmountCent`，`hkp-mp` 券卡片和结算页也只按 `discountAmountCent` 渲染
   - 所以如果后台真的配置折扣券，当前小程序不是“折扣计算更精确一点或少一点”的问题，而是拿不到折扣率和封顶额，只能退化成普通金额券/泛化“券”展示；这条不一定先导致券消失，但会让折扣券展示和可理解性失真
   - 另外还有一组后台模板维度在同源时被整体丢掉：`excludeObjectIds`、`channels`、`availableTimeRanges`
   - `hkp-admin` 券模板表单和 payload 已经支持这些字段，但 `syncPromotionCouponTemplate -> upsertPromotionCouponTemplate` 当前完全不传；`promotion_coupon_template` 现有表结构里也没有排除对象、渠道、日内时段这三类列
   - 结果是三类具体风险：
     - 排除对象规则会失真：后台明明把某些商品/对象放进 `excludeObjectIds`，`promotion` 侧当前只有正向 `target_ids`，没有任何排除条件，小程序 `available` 可能仍把券放给被排除商品
     - 渠道投放会失真：后台模板可以只投某些渠道，但 `promotion` 同源表和 `member/coupons` / `available` 查询都不看 `channels`，所以非 `miniProgram` 专属券理论上也可能出现在小程序
     - 日内时段会失真：后台模板支持 `availableTimeRanges`，但小程序 `available` 请求只带日期，不带时段；`promotion` 侧也只有 `holiday_available + valid_start/end_at`，没有日内时间窗过滤，所以限早餐/午后/夜场这类券当前只能退化成“整天可用”
   - 再往前追一层，后台对象范围本身也在入口就断了：`hkp-admin` 提交券模板时只传 `applicableObjectIds`，并没有 `targetScope`；而 `syncPromotionCouponTemplate` 当前直接读 `payload.get("targetScope")`，缺省就写成 `ORDER`
   - 这意味着即使后台运营实际上配置的是“限定某些商品/对象可用”，promotion 同源模板也可能先被写成整单券，再叠加 `target_ids` 缺失，最终在小程序里彻底放宽
   - `availableWeekDays` 也属于同类丢失字段：后台模板支持按星期限制可用，但 `promotion` 表结构和 `available` 请求都没有星期维度，所以“仅周末/工作日可用”的券当前会退化成按自然日整天可用
   - 还有一条直接影响优惠试算的命名错位：`hkp-admin` 券模板 payload 传的是 `stackingPolicyId`，而 `syncPromotionCouponTemplate` 当前只读 `mutualGroupCode/mutexGroup`
   - 这意味着后台即使已经给模板绑定了共享互斥方案，`promotion_coupon_template.mutual_group_code` 现在也可能一直是空；而 `PromotionOptimizer.compatible(...)` 和 `mutualExclusionMessages(...)` 恰好就是按 `mutualGroupCode` 做同组互斥判定
   - 结果不是“后台少展示一个标签”，而是小程序试算/锁券时，同一互斥组的券可能被误判成可同时使用；`available`/`quote` 里回给前端的 `mutexGroup` 也会跟着缺失或失真
   - 退款返还口径也存在配置与运行态脱节：`hkp-admin` 表单会提交 `refundReturnPolicy`，但当前 promotion `refundReturnCoupons(...)` 只是按 `userId + orderNo + couponNos` 找已核销券后统一执行退回，不会读取模板上的 `returnOnFullRefund/noReturnAfterRedeem/manualReview/partialReturn`
   - 这意味着后台模板即使配置了“核销后不返还”或“人工审核返还”，当前小程序退券主链路也可能仍按通用退回逻辑执行，和模板配置不一致
   - `issueRules` 也还没有进入小程序领券运行态：`hkp-admin` 券模板 payload 会提交 `issueRules`，`admin-config` 侧也会默认补 `payload.putIfAbsent("issueRules", List.of())`；但当前 `promotion_coupon_template` 表结构、`selectClaimableTemplates/selectClaimableTemplateForUpdate`、`PromotionCouponTemplateRecord/PromotionCouponTemplateView`、以及 `couponPackages/claimCoupon` 整条链路都不接这组规则，只按 `sceneType + issue_start/end_at + stock + perUserLimit` 判定是否可领
   - 这意味着后台即使配置了“积分兑换/等级专享/渠道专享/定向发放”等领券规则，小程序领券中心当前也可能把本不该展示、或本不该直接可领的模板直接放出来；其中 `perUserLimit` 之所以还生效，只是因为它被单独同步成了模板列，不代表 `issueRules` 整体已经进入运行态
   - `validityType/validDaysAfterClaim` 也存在配置与出券脱节：后台模板支持 `validityType = afterClaim` 和 `validDaysAfterClaim`，但 `syncPromotionCouponTemplate` 当前只同步固定 `validStartAt/validEndAt`；promotion `issueCoupon(...)` 和 `insertMemberCoupon` 也只是把模板 `validEndAt` 写进会员券 `expired_at`
   - 这意味着后台明明配置的是“领取后 N 天有效”，当前小程序真正领到的券仍可能沿用模板固定截止时间，而不是按领取时刻生成相对有效期
   - 相对地，`maxRedemptionPerOrder` 和 `transferable/transferLimit/transferDescription` 当前先不要误判成这一轮小程序 P0：现有 `hkp-mp` 酒店和票务结算页都只维护单个 `selectedCouponId`，提交给后端时也是包装成单元素 `selectedCouponNos`；商城结算页则只展示“已自动匹配当前订单”，并没有手动多券选择入口；仓库里也没看到任何优惠券转赠 service 或 page
   - 但这不代表后端已经承接这两组字段：promotion `PromotionQuoteRequest` 实际允许 `selectedCouponNos` 多选，但 `toCouponCandidates(...)` 当前不会按模板 `maxRedemptionPerOrder` 做每单限次；BFF/promotion 返回视图和路由里也没有任何转赠相关字段或接口
   - 所以这两组字段现在更准确的定性是“未进入当前小程序主链路，但后端运行态也未就绪”；只要后续前端开放多券选择或转赠入口，它们就会立刻变成真实运行态 gap
   - 还有一条已经影响当前小程序语义、但很容易被名字掩盖的 gap：`/api/bff/member/coupon-packages` 现在并不承接后台真实券包域。`promotion` 当前 `couponPackages(...)` 直接从 `promotion_coupon_template` 查“可领取模板”，`toPackageView(...)` 把单张模板包一层 `packageName = templateName + "券包"`，再用 `List.of(coupon)` 伪装成券包
   - 但后台 `hkp-admin/admin-config` 其实有完整的真实券包模型：`coupon-packages`、`packageItems`、券包赠送、券包实例、包内券有效期/生效方式覆盖等都已经单独建模；而当前小程序领券中心 `toPackageCoupon(...)` 只读取 `couponPackage.coupons?.[0]`，本质上把券包当成“第一张券的卡片”
   - 领取动作本身也证明了这不是“真券包只是在展示层被简化”这么轻：当前小程序 `claimBffCoupon(...)` 只提交 `templateNo`，promotion `PromotionCouponClaimRequest` 也只接 `templateNo`，`PromotionCouponClaimResponse` 只返回单张 `coupon`
   - 前端类型面也已经把这条语义收窄固化了：`BffCouponPackageView` 当前只有 `packageName/coupons/claimable/reason`，没有 `packageItems/claimLimitPerMember/availableStock/totalFaceValue`；`MemberCouponCenterCoupon` 也只是 `title/amountText/thresholdText/validityText/actionText` 的扁平卡片模型
   - 这意味着只要后台开始配置真实多券包，当前小程序和 BFF/promotion 都会把它静默压扁成单券：包内多张券、包级库存/面额、子项有效期/生效方式覆盖都不会真实进入当前领券中心展示和领取语义
   - 所以可以把现象拆成两类：
     - `member/coupons` 和 `available` 都没有：优先看 `promotion` 同源券资产是否根本没写进去，或会员 `externalUserId` 是否为空
     - `member/coupons` 有、`available` 没有：优先看 `sceneType`、`couponStatus`、订单金额和日期过滤；如果模板本来就是多业态券，还要确认 `promotion_coupon_template.scene_type` 没被首项场景收窄
     - `member/coupons` 有、`available` 也有，但命中商品不对：优先看 `promotion_coupon_template.target_scope/target_ids` 是否根本没同步进去，以及后台 `excludeObjectIds` 是否在同源时被完全丢失
     - 后台明明只配了其他渠道、某个营业时段或某几个星期，小程序却还能看到/能用：优先看 `channels`、`availableWeekDays`、`availableTimeRanges` 是否压根没有进入 `promotion` 同源和 BFF 查询入参
     - 后台明明绑定了同一个共享互斥方案，小程序试算却允许同组券一起用：优先看 `stackingPolicyId -> mutual_group_code` 是否在同源时直接断掉
     - 后台明明配置了“核销后不返还/人工审核返还/按比例返还”，小程序退款却仍统一退券：优先看 `refundReturnPolicy` 是否从模板配置一路断到 `refundReturnCoupons(...)`
     - 后台明明配置了“积分兑换/等级专享/渠道专享/定向发放”，小程序领券中心却仍直接展示并允许领取：优先看 `issueRules` 是否根本没有进入 `couponPackages/claimCoupon` 判定链路
     - 后台明明配置了“领取后 7 天有效/领取后 30 天有效”，用户实际领券后却还是固定到模板截止日：优先看 `validityType/validDaysAfterClaim` 是否只停在后台模板 payload，没有进入 `issueCoupon -> expired_at` 出券逻辑

对应的模块级派窗应当是：

- `admin-config/member`：`profiles/lookup` 500
- `admin-config/marketing`：会员发券、发券任务执行、worker 就绪/消费
- `xxl-job/异步任务`：当前仓库未见 CRM 发券 READY 任务 consumer，实现缺口需要单独确认
- `promotion-service`：同源券资产写入、`memberCoupons/availableCoupons` 过滤口径
- `bff-service`：只负责登录态 `externalUserId` 透传，不是这条运行态 500 的主责任模块

### 2. 票务后台一致性剩余 gap 已收敛为验收证据，不是缺接口

前端最新票务文档把剩余缺口压成“后台票码实例和核销流水一致性证据”，这点按当前后端源码继续下钻后，可以明确不是缺接口：

1. 票码实例列表和详情已经支持按订单追溯
   - `GET /api/admin-config/ticket/instances` 当前显式支持 `ticketNo/orderNo/productId/status/page/size`
   - `TicketAdminMapper.xml` 已按 `t.order_no ILIKE CONCAT('%', #{orderNo}, '%')` 过滤
   - `GET /api/admin-config/ticket/instances/{ticketNo}` 详情会返回 `orderNo/status/remainingUseTimes/usedTimes/verifyPoint/lastVerifiedAt`，并在 `operationLogs[]` 里附带 `beforeStatus/afterStatus/operatedAt`

2. 票码核销流水已经支持按同单关键字追
   - `GET /api/admin-config/ticket/verifications` 虽然 controller 层只暴露 `keyword/status/page/size`，没有单独的 `orderNo` query
   - 但底层 `TicketVerificationFilters` 已把 `l.order_no` 放进 `keyword` 模糊匹配，所以可以直接拿 `orderNo` 当 `keyword` 查同单 verify 流水
   - 这条接口返回的字段里已经有 `verificationNo/ticketNo/orderNo/status/verifyPoint/beforeStatus/afterStatus/verifiedAt`

3. 订单履约侧也有同单核销视角
   - `GET /api/admin-config/orders/fulfillment/ticket-verifications` 基于 `park_order_fulfillment` 出票/核销事实表查询
   - 同样没有单独 `orderNo` query，但 `keyword` 已覆盖 `o.order_no/f.voucher_code/f.vendor_order_no`
   - 返回字段已经包含 `verificationId/orderNo/ticketCode/verificationStatus/gateName/verifiedAt/refundStatus`

4. 所以票务当前剩余 gap 已经非常具体
   - 不是“后台缺核销接口”
   - 而是“要拿一张真实已出票并已核销的订单，把 `订单详情 -> admin_ticket_instance -> admin_ticket_instance_operation_log -> park_order_fulfillment` 四处状态对齐证据补齐”
   - 缺的主要是有效后台登录态和同单样本复验，不是新增后端路由

### 3. 商城仍缺真实业务样本验收

商城展示和购物车读接口空态已经稳定，但仍缺真实数据闭环验收：

- 真实商品详情 `GET /api/bff/mall/products/{spuId}`
- 真实加购/改数量/删除 `POST/PATCH/DELETE /api/bff/mall/cart/items/**`
- 真实购物车结算草稿
- 商城统一订单 `POST /api/bff/orders/confirm`

当前只能证明空态兼容，不应宣称真实商城交易已经闭环。

#### 商城/支付真实闭环的实际服务断点

这条链路当前不是“没接口”，而是需要按真实业务样本把每一段都走通：

1. 商品详情和购物车
   - `GET /api/bff/mall/products/{spuId}` 已由 `BffMallController.product` 直连 `admin-config` 商品详情
   - 购物车 `GET/POST/PATCH/DELETE /api/bff/mall/cart/**` 已由 `BffMallCartController + BffMallCartService` 落地
   - 购物车和详情都严格依赖同一组商品门槛：`publishStatus=published`、`saleStatus=onSale`、`channels` 包含 `miniProgram`
   - 所以“商品详情打不开”或“加购失败”首先要查商品发布态、在售态、SKU 库存和小程序渠道，不要先怀疑订单服务

2. 统一确认单和创建单
   - `POST /api/bff/orders/confirm` 走 `BffOrderController.confirm -> OrderController.confirm -> UnifiedOrderService.prepare`
   - 商城场景会进入 `prepareMall`
   - 这里已经做了真实校验：`itemId/skuId/channel` 命中商品目录、SKU 在售、库存足够，然后再去 `promotion.quote`
   - `POST /api/bff/orders` 继续走 `createUnified -> UnifiedOrderService.create -> callPromotionLock -> insertOrder`
   - 所以商城下单闭环至少要有一组真实可售商品、真实 SKU、真实库存和可通过促销试算的参数样本

3. 真实支付参数
   - BFF 发起支付时已经会把 `sceneType`、`orderNo`、`amountCent` 组进 `prepayRequest`
   - `pay-service` 的 `PayService.prepay` 已经会返回 `PrepayResponse.paymentParams`
   - `PayProperties.resolveWechat` 也已经按 `sceneType` 选择对应微信商户配置
   - 所以如果前端仍在走本地确认弹窗，优先不是补代码，而是确认：
     - 当前场景商户配置是否完整
     - 当前订单是否真的进入了 `prepay`
     - 前端在 `paymentParams` 为空时是否还保留了本地成功态

4. 票务和商城支付要分开看
   - 当前票务单也已经恢复真实微信支付，和商城/酒店一样都必须依赖真实 `paymentParams`
   - 差别不再是“票务免支付、商城真实支付”，而是 `sceneType=TICKET` 会命中票务商户与出票链路，`MALL/HOTEL` 走各自支付与履约链路
   - 所以“支付没拉起来”要先分是 `TICKET` 还是 `MALL/HOTEL`，看样本、商户和履约动作，不能混看

对应的模块级派窗应当是：

- `admin-config/mall`：真实商品、SKU、库存、发布态、渠道样本
- `bff/mall`：商品详情与购物车行为复验
- `order-service`：`confirm/create` 真实样本校验
- `pay-service`：分场景商户配置和 `paymentParams` 出参
- 前端：无 `paymentParams` 时禁止继续走本地成功态

### 4. 餐饮小程序 BFF 仍未完成

`pkg-dining/pages/checkout/index` 在前端契约里仍明确标记为未完成，当前不能对外宣称餐饮小程序真实后端闭环。

### 5. 小程序其余 mock/本地态页面仍未纳入这轮前端契约清单

本次 `hkp-admin/docs/codex/admin-api-requirements/mp-bff-requirements/` 聚焦的是券、K 币、票务、酒店、商城和少量 CRM 入口。餐饮、售后、评价、物流、成长值、园区导览、收藏、搜索和支付本地闭环并未进入这轮契约核验范围，因此不能因为这轮 route 对齐就推断“小程序全量页面都已去 mock”。分享/提现已按分销模块口径排除，不纳入本轮对接判断。

### 6. 剩余 gap 的收口验收矩阵

下面这张表不是“建议”，而是后续判断是否真正闭环时应看的最小证据面。少一项，就不能算这条链路真的收口。

| gap | 最小真实样本 | 至少要看到的接口证据 | 至少要看到的跨服务/数据证据 | 才能算完成的标准 |
| --- | --- | --- | --- | --- |
| `profiles/lookup` 500 | 1 组真实手机号或会员号查询样本 | `GET /api/admin-config/members/profiles/lookup` 不再 500，能稳定返回“已存在/可创建”其中一种结果 | `admin-config` 内部会员查询链路可正常命中，不再出现 mapper/组装异常 | 连续对 `keyword/memberNo/phone/cardNo` 中至少 2 类入参复测，不报 500，不返回前端无法消费的空壳数据 |
| 后台会员发券 | 1 个真实 `memberNo` + 1 个真实 `couponTemplateId` | `POST /api/admin-config/marketing/member-coupon-assets/{memberNo}/grant` 200，返回 `taskId/couponNos/successCount` | 同一批次至少同时存在：CRM 发券任务、`admin-config` 侧会员券实例、`promotion` 同源券资产 | 管理端发券成功后，小程序 `GET /api/bff/member/coupons` 能看到同一 `couponNo` |
| 发券任务执行 | 1 个 `SINGLE` 任务，1 个 `IMPORT/SEGMENT` 或超阈值任务 | `PATCH /api/admin-config/marketing/issue-tasks/{id}/operation` 对同步任务返回完成态，对大任务返回 `READY` 而不是伪成功 | `READY` 任务必须有 shard / flow log，并能证明后续被 worker 消费或当前环境明确无 worker | 不能只看到接口 200；必须能说明任务到底是同步完成，还是异步待执行并已被消费 |
| 小程序我的券可见性 | 1 张后台新发券 + 1 张历史 CRM 券 | `GET /api/bff/member/coupons` 能按当前登录用户读到目标券 | 目标会员档案必须有可用 `externalUserId`，且 `promotion` 同源券资产已写入该用户 | 新发券和历史券至少各 1 张，在小程序登录态下都能读到 |
| 小程序可用券过滤 | 1 个带 `itemIds/skuIds` 的真实商城或票务确认样本；如后台支持多业态券，再补 1 组跨场景样本；如后台启用了排除对象/限定渠道/限定星期/限定时段，再各补 1 组反例样本 | `GET /api/bff/promotion/coupons/available` 能返回预期命中券，且错误券被正确排除 | `promotion` 侧 `sceneType/couponStatus/target_scope/target_ids/日期/金额` 过滤与券模板配置一致；尤其要确认 `promotion_coupon_template.target_scope/target_ids` 已从后台模板真实同步，而不是默认 `ORDER` 或空值；多业态模板不能在同源时被压成首项 `scene_type`；后台 `excludeObjectIds/channels/availableWeekDays/availableTimeRanges` 也不能在同源时被整体丢掉 | 不能只证明“有券”；要证明“该返回的返回，不该返回的不返回”，目标商品券不会因为 `target_scope/target_ids` 丢失被误放宽成整单券，多业态券不会因为 `scene_type` 首项收窄而在其他场景消失，被排除商品/非小程序渠道/非可用星期/非可用时段也不会误放券 |
| 小程序领券中心真实券包语义 | 1 个后台真实配置的多券包样本，至少包含 2 张不同模板券 + 1 个真实登录用户样本 | `GET /api/bff/member/coupon-packages` 返回的券包结构能表达真实 `packageItems`，`POST /api/bff/promotion/coupons/claim` 或同类领券动作能落出整包结果，而不是只领出第一张券 | BFF/promotion 不能再把 `promotion_coupon_template` 一对一伪装成 `couponPackage`；如果继续叫“券包”，就必须真实承接后台 `coupon-packages/packageItems` 语义；前端 `BffCouponPackageView/MemberCouponCenterCoupon` 也必须能承载包级库存、领取上限和包内券组成，而不是只剩 `coupons[0] + 扁平卡片文案` | 不能只证明“领券中心能显示卡片”；要证明多券包不会被静默压扁成 `coupons[0]`，包级名称、包内券组成、子项有效期/生效方式覆盖和领取结果都能被真实表达 |
| 小程序领券规则口径 | 1 张配置“积分兑换/等级专享/渠道专享/定向发放”中至少 1 类 `issueRules` 的真实券模板 + 1 个不满足规则的用户样本 + 1 个满足规则的用户样本 | `GET /api/bff/member/coupon-packages` 和 `POST /api/bff/promotion/coupons/claim` 对不满足规则的用户不会误展示/误领取，对满足规则的用户可正常领取 | 模板 `issueRules` 必须真实进入 `promotion` 领券查询和领取判定，不能只停留在 `admin-config` 记录 payload；如果当前业务决定小程序不支持某类规则，也要在模板配置和前端入口层明确收敛，而不是后端静默忽略 | 不能只证明“能领到券”；要证明领券中心不会把本不该开放的模板直接放出来，也不会让不满足等级/渠道/发放方式的用户直接领券 |
| 券互斥/同享口径 | 2 张后台绑定同一共享互斥方案的真实券模板 + 1 个真实确认单样本 | `POST /api/bff/promotion/quote` 或 `POST /api/bff/orders/confirm` 能稳定给出同组券互斥结果，不会把同组券同时判成可叠加 | 后台 `stackingPolicyId` 已真实落到 `promotion_coupon_template.mutual_group_code`，且 `PromotionOptimizer` 的互斥消息与前端看到的 `mutexGroup` 一致 | 不能只证明“接口能返回券”；要证明同一互斥组的券不会在小程序试算里被误判成可同时使用，并且互斥提示口径一致 |
| 退款退券口径 | 1 张配置“核销后不返还”或“人工审核返还”的真实券 + 1 个真实退款单样本 | `POST /api/bff/promotion/coupons/refund-return` 或订单退款链路返回结果与模板返还口径一致，不是统一退券 | 模板 `refundReturnPolicy` 必须真实进入运行态判定；若是人工审核，则至少能看到挂起/待审核而不是直接 returned | 不能只证明“退款后接口 200”；要证明后台模板配置的返还口径会真实改变退券行为，而不是所有券都走同一套通用退回逻辑 |
| 领取后有效天数口径 | 1 张配置 `validityType=afterClaim`、`validDaysAfterClaim>0` 的真实券模板 + 1 个真实领券样本 | `POST /api/bff/promotion/coupons/claim` 成功后，`GET /api/bff/member/coupons` 返回的该券有效期与实际领取时间对齐 | 模板 `validityType/validDaysAfterClaim` 必须真实进入出券逻辑，会员券 `expired_at` 不能只是复用模板固定 `validEndAt` | 不能只证明“券能领出来”；要证明“领取后 N 天有效”会体现在实际券实例的有效期上，而不是被静默退化成固定日期券 |
| 折扣券展示口径 | 1 张真实折扣券模板 + 1 张发到真实登录用户的折扣券 | 管理端保存折扣券后，小程序 `GET /api/bff/member/coupons` 或领券中心返回的字段足以展示折扣率/封顶额 | `promotion_coupon_template.discount_percent/max_discount_cent` 已真实落库，且 BFF/小程序不再只靠 `discountAmountCent` 渲染 | 不能只证明“折扣券能查到”；要证明小程序能把它展示成折扣券，而不是退化成普通金额券或泛化“券” |
| 成长值真实聚合和流水 | 1 个真实登录会员 + 至少 1 条真实成长值流水 | `GET /api/bff/crm/growth` 或等价聚合接口能返回 `member/levels/levelRuleIntro/growthRuleSections`，`GET /api/bff/crm/growth/records` 或等价分页接口能返回真实 `growthRecords` | `profile/center` 的 `avatar/growthValue/levels`、`crm_member_level_rule` 阈值、`admin_member_growth_record` 流水在同一会员上保持一致；不能再由前端本地常量拼规则和流水 | 不能只证明“growthValue 有值”；要证明成长值首页和明细页都能从真实接口渲染，等级阈值、规则文案、流水时间和值都与后台同源数据对得上 |
| 园区导览公开适配 | 1 个真实导览配置样本 | 新的 `park-guide` 读接口能直接返回 `title/imageSrc/sections[]`，并与当前页面的无登录行为一致 | 底层导览内容必须来自 CMS/兼容内容同源配置，而不是继续本地写死；如果决定要求登录，也必须同步收口前端页面和 BFF `publicPaths` | 不能只证明“CMS 资源位能查到”；要证明当前导览页不再吃 mock，字段模型和公开/登录口径都与真实后端一致 |
| 收藏同步口径 | 1 个真实登录会员 + 至少 2 个收藏商品样本；如要求跨设备同步，再补 2 端登录样本 | 若业务要求同步，则 `GET/POST/DELETE favorites` 与收藏页显示一致；若业务决定本地态，则收藏页和需求口径明确不再宣称跨设备同步 | 如果要求同步，收藏明细和 `favoriteCount` 必须来自同一后端源；不能再出现本地已收藏但后端摘要不变、或换设备收藏全丢的断链 | 不能只证明“本地点收藏有 toast”；要证明收藏到底是本地态还是登录态同步，并且产品口径、摘要数字和收藏页行为一致 |
| 商城真实商品详情 | 1 个真实 `spuId` | `GET /api/bff/mall/products/{spuId}` 200，返回真实商品而不是空态 | `admin-config` 商品需同时满足 `published/onSale/channels 包含 miniProgram` | 商品详情可打开，字段完整，小程序可继续加购或下单 |
| 商城购物车真实写读 | 1 个真实商品 SKU | `POST/PATCH/DELETE/GET /api/bff/mall/cart/**` 全链路成功 | Redis 购物车状态与 `admin-config` 商品当前在售状态一致，失效商品不会被伪保留 | 新增、改数量、删除、回读数量和金额都一致 |
| 商城确认单/创建单 | 1 组真实 `itemId+skuId+quantity` | `POST /api/bff/orders/confirm`、`POST /api/bff/orders` 都成功 | `order-service` 的 `prepareMall -> promotion.quote -> lock -> insertOrder` 全链路打通 | 能拿到真实确认单金额、真实订单号、真实 promotion lock，而不是只停在空态 |
| 商城真实支付参数 | 1 张真实商城订单 | `POST /api/bff/orders/{orderNo}/pay` 或 `/api/bff/pay/prepay` 返回真实 `paymentParams` | `pay-service` 场景商户配置完整，`paymentParams` 非空 | 前端能真正拉起支付，且无 `paymentParams` 时不会再走本地成功弹窗 |
| 票务与商城支付分流 | 1 张票务单 + 1 张商城单 | 票务单和商城单都返回真实 `paymentParams`，但命中不同 `sceneType`、商户和履约链路 | 票务与商城在 `sceneType -> mchId -> 支付后动作` 上被正确区分，互不串逻辑 | 不能只验证一种场景就声称“支付闭环已恢复” |
| 票务后台票码实例/核销流水一致性 | 1 张真实已出票并已核销的票务订单 | `GET /api/admin-config/ticket/instances?orderNo={orderNo}` 至少命中目标票码，`GET /api/admin-config/ticket/verifications?keyword={orderNo}` 或 `GET /api/admin-config/orders/fulfillment/ticket-verifications?keyword={orderNo}` 至少命中目标核销记录 | `admin_ticket_instance`、`admin_ticket_instance_operation_log`、`park_order_fulfillment` 与小程序订单详情在同一 `orderNo/ticketNo(or voucherCode)` 上状态一致 | 能证明同单在后台票码实例是 `used/remainingUseTimes=0(or 对应次数)`，有 verify 流水，履约视图是 `verified` 或等价终态，且时间点与小程序详情 `USED/FULFILLED/usedNum` 对得上 |

这张矩阵对应一个硬约束：

- 看到单个接口 `200`，不等于闭环。
- 看到单个服务有记录，也不等于闭环。
- 只有“接口行为 + 同源数据 + 小程序可见性/可操作性”三件事同时成立，才算这一条 gap 真正收口。

### 7. 剩余真实 gap 的执行矩阵

到这一步，后续工作不该再按“有没有路由”来派，而应按“谁要写代码、谁要给样本、谁只需要补证据”来派。

| gap 类别 | 当前更准确的定性 | 主责任模块/角色 | 依赖方 | 第一优先动作 | 收口证据看哪里 |
| --- | --- | --- | --- | --- | --- |
| 券运行态与模板同源 | 不是缺 BFF 路由，而是 `admin-config -> promotion` 同源写入、模板字段同步、READY 任务消费和小程序可见性没闭环 | `admin-config/member`、`admin-config/marketing`、`promotion-service`、如需则 `xxl-job` | 业务提供真实会员、模板、历史券样本；前端只需用现有接口复验 | 先拿 1 个真实 `memberNo + couponTemplateId + 历史券号`，逐条打通 `grant -> promotion_member_coupon -> member/coupons -> available`，同时确认 READY 任务是否真有 consumer | 本文档“1. 券链路运行态仍未闭环”和收口验收矩阵中券相关各行 |
| 商城真实样本与支付参数 | 不是缺订单/支付路由，而是缺真实商品、SKU、库存、渠道、商户配置和前端无参失败收口 | `admin-config/mall`、`order-service`、`pay-service`、`bff-service` | 前端结算页、支付页；业务提供真实商城商品和支付场景样本 | 先用 1 组真实 `spuId+skuId+quantity` 跑通 `detail -> cart -> confirm -> create -> pay`，不要先补代码分支 | 本文档“3. 商城仍缺真实业务样本验收”和收口验收矩阵中商城/支付各行 |
| 售后/物流/评价 | 这是当前仍然真实缺小程序 BFF 的页面级能力，不是单纯运营样本问题 | `order-service` + `bff-service` | 前端要补 `orderNo/itemId/spuId/aftersaleNo` 等对象标识；产品定口径 | 先按 `售后 -> 物流 -> 评价` 顺序补 member 侧接口，再让前端去掉本地 mock 和假成功态 | `8.5 页面级派单总表`、`8.6 模块级实现落点`、收口验收矩阵对应行 |
| 票务后台一致性证据 | 不是缺后台接口，而是缺同单对账证据 | `admin-config/ticket`、`admin-config/order fulfillment`、测试/业务样本 | 业务或测试提供 1 张真实已出票且已核销订单；需要有效后台登录态 | 先追 1 张真实订单，把 `订单详情 -> ticket instances -> verifications -> fulfillment` 四处状态对齐 | 本文档“2. 票务后台一致性剩余 gap 已收敛为验收证据”和收口验收矩阵最后一行 |
| 成长值/园区导览/条件性收藏 | 这是 P1 能力缺口，不阻断主交易，但页面已上线或口径未定，不应继续放任 mock/本地态 | `member-service + bff-service`、`bff-service + CMS`、必要时 `member/mall` | 产品要定成长值文案来源、导览公开/登录口径、收藏是否跨设备同步 | 先定产品口径，再补最薄接口面：成长值聚合与流水、导览适配读接口、收藏同步仅在业务确认时才做 | `8.5 页面级派单总表`、`8.6 模块级实现落点` 和收口验收矩阵相关行 |
| 餐饮/分销模块/搜索配套 | 当前不属于本轮军令部主战场 | 暂不派后台编码 | 业务定是否立项；前端可保持占位或本地态 | 不要把这类范围外问题继续混进本轮 P0 | 本文档“0. 最小真实 gap 清单”第 4 类和“5. 小程序其余 mock/本地态页面仍未纳入这轮前端契约清单” |

### 7.1 可直接派窗的模块级军令模板

下面这些模板不是分析结论，而是后续可以直接复制给对应窗口的任务描述。每条都只保留主责任、依赖样本和完成标准，避免二次转述失真。

#### 模板 A：券运行态与模板同源

```text
交给军令部后端窗口：券链路运行态
- 责任模块：admin-config/member、admin-config/marketing、promotion-service；如 READY 任务无人消费，再加 xxl-job
- 先做 4 件事：
  1. 复现并修掉 GET /api/admin-config/members/profiles/lookup 的 500
  2. 用 1 个真实 memberNo + couponTemplateId 跑通 grant -> promotion_member_coupon -> member/coupons -> available
  3. 核对模板同源：target_scope/target_ids/scene_type/mutual_group_code/issueRules/validityType/refundReturnPolicy
  4. 证明 READY 发券任务是否有 consumer；没有就补或明确停用
- 依赖输入：真实会员样本、真实模板样本、1 张历史 CRM 券号
- 禁止误判：
  - grant 接口 200 不算闭环
  - admin-config 侧有券实例不算闭环
  - 小程序 member/coupons 和 available 看不到同一 couponNo，就算没完成
- 完成标准：
  - profiles/lookup 不再 500
  - 新发券和历史券都能在小程序登录态读到
  - 可用券过滤与模板规则一致
  - READY 任务要么可消费，要么被明确从运行态移除
```

#### 模板 B：商城真实样本与支付参数

```text
交给军令部后端窗口：商城真实样本 + 支付参数
- 责任模块：admin-config/mall、order-service、pay-service、bff-service
- 先做 3 件事：
  1. 准备 1 组真实商城 spuId + skuId + quantity 样本，确认 published/onSale/channels=miniProgram
  2. 跑通 detail -> cart -> confirm -> create -> pay 全链路
  3. 确认 pay-service 返回真实 paymentParams，前端无 paymentParams 时不再走本地成功态
- 依赖输入：真实商品、真实 SKU、真实库存、真实支付商户配置
- 禁止误判：
  - 空态接口 200 不算商城闭环
  - create 成功但 pay 没有 paymentParams 不算支付闭环
  - 票务恢复真实微信支付并不等于商城支付样本已跑通
- 完成标准：
  - 商品详情、购物车、确认单、创建单、支付单都能用真实样本跑通
  - paymentParams 非空且商城能真实拉起支付
```

#### 模板 C：售后、物流、评价

```text
交给军令部后端窗口：售后/物流/评价
- 责任模块：order-service + bff-service
- 先做 3 件事：
  1. 按顺序补 member 侧售后列表/提交/进度
  2. 补 member 侧物流详情；若保留按钮，再补 confirm-receive
  3. 补 review-meta、评价提交、商品评价列表
- 依赖输入：前端先补 orderNo/itemId/spuId/aftersaleNo 等对象标识；产品确认售后与评价口径
- 禁止误判：
  - 现有 refunds/cancel 路由不等于售后页闭环
  - logistics 页面能展示 mock 轨迹不算完成
  - 图片上传接口存在，不等于评价链路可用
- 完成标准：
  - aftersale/logistics/review 三组页面都不再走 resolveMockData
  - 对象标识传递完整
  - 会员侧真实读写链路能闭环
```

#### 模板 D：票务后台一致性证据

```text
交给测试/后台验证窗口：票务后台一致性证据
- 主责任：admin-config/ticket、admin-config/order fulfillment；需要测试或业务提供真实已核销订单
- 先做 1 件事：
  - 拿 1 张真实已出票且已核销订单，逐条对齐：
    1. 小程序订单详情
    2. admin_ticket_instance
    3. admin_ticket_instance_operation_log
    4. park_order_fulfillment
- 依赖输入：有效后台登录态、真实 orderNo/ticketNo/voucherCode
- 禁止误判：
  - 只有 ticket instance 不算闭环
  - 只有 verification 记录不算闭环
  - 只有小程序状态正确也不算闭环
- 完成标准：
  - 四处状态和时间点能对齐到同一单
  - 可以证明已核销订单在后台实例、核销流水和履约视图都一致
```

#### 模板 E：成长值、园区导览、条件性收藏

```text
交给军令部后端窗口：P1 能力缺口
- 责任模块：
  - 成长值：member-service + bff-service
  - 园区导览：bff-service + CMS 复用
  - 收藏：仅在业务确认跨设备同步时，再加 member/mall
- 先做 3 件事：
  1. 产品先定成长值文案来源、导览公开/登录口径、收藏是否跨设备同步
  2. 成长值复用现有 growthValue/levels/后台 growthRecords，补 member 侧 growth aggregate/records
  3. 园区导览补公开适配读接口，不直接复用受保护 `/purchase/resources` 或 `/cms/resources/**`；收藏仅在业务确认后再建后端实体
- 依赖输入：产品口径，不是先补一堆泛接口
- 禁止误判：
  - profile/center 已有 growthValue，不等于成长值页闭环
  - 后台已有 growthRecords，不等于小程序成长值两页已接通
  - CMS 资源位能查到，不等于 park-guide 页面模型可用，也不等于当前公开页口径正确
  - 本地点收藏有 toast，或后端只有 favoriteCount 摘要，不等于收藏同步闭环
- 完成标准：
  - 成长值页不再吃本地常量
  - park-guide 不再吃 mock，且公开/登录口径明确
  - 收藏只有在业务要求同步时才进入 backend gap 完成标准
```

### 7.2 按窗口输出顺序的最终派单稿

如果后续真的要开多个窗口并行推进，建议不要按“谁先有空”发，而是按下面顺序发。这样最前面的窗口先解决运行态和真实样本，后面的编码窗口不会在假前提上继续做无效劳动。

#### 派窗 1：券运行态窗口

```text
交给军令部后端窗口 1：券链路运行态
- 先打：admin-config/member、admin-config/marketing、promotion-service；如 READY 任务无人消费，再补 xxl-job
- 目标：先把 profiles/lookup 500、grant 同源券资产、READY 任务消费、历史券可见性打通
- 样本：1 个真实 memberNo、1 个真实 couponTemplateId、1 张历史 CRM 券号
- 通过标准：新发券和历史券都能在 member/coupons + available 看到；可用券过滤和模板规则一致
- 参考：本文档 1、6、7、7.1 模板 A
```

#### 派窗 2：商城样本与支付窗口

```text
交给军令部后端窗口 2：商城真实样本 + 支付参数
- 先打：admin-config/mall、order-service、pay-service、bff-service
- 目标：用真实 spuId+skuId+quantity 跑通 detail -> cart -> confirm -> create -> pay
- 样本：真实商品、真实 SKU、真实库存、真实微信支付配置
- 通过标准：paymentParams 非空，商城不再停留在空态兼容，前端无 paymentParams 时不再走本地成功态
- 参考：本文档 3、6、7、7.1 模板 B
```

#### 派窗 3：售后物流评价窗口

```text
交给军令部后端窗口 3：售后 / 物流 / 评价
- 先打：order-service + bff-service
- 目标：补 member 侧售后列表/提交/进度、物流详情/确认收货、review-meta/评价提交/商品评价列表
- 前置依赖：前端先补 orderNo/itemId/spuId/aftersaleNo 等对象标识
- 通过标准：aftersale/logistics/review 三组页面都不再走 resolveMockData，本地假成功态去掉
- 参考：本文档 8.5、8.6、6、7、7.1 模板 C
```

#### 派窗 4：票务一致性验证窗口

```text
交给测试或后台验证窗口：票务后台一致性证据
- 先打：admin-config/ticket、admin-config/order fulfillment
- 目标：拿 1 张真实已出票且已核销订单，对齐小程序订单详情、ticket instance、operation log、fulfillment
- 样本：真实 orderNo/ticketNo/voucherCode + 有效后台登录态
- 通过标准：四处状态与时间点能对齐到同一单
- 参考：本文档 2、6、7、7.1 模板 D
```

#### 派窗 5：P1 能力窗口

```text
交给军令部后端窗口 5：成长值 / 园区导览 / 条件性收藏
- 先打：member-service + bff-service、bff-service + CMS；收藏仅在业务确认跨设备同步时再做
- 目标：补 growth aggregate/records、park-guide 公开适配读接口，并在业务确认后决定是否做收藏同步
- 前置依赖：产品先定成长值文案来源、导览公开/登录口径、收藏是否跨设备同步
- 通过标准：成长值页不再吃本地常量且复用现有 growth 数据，park-guide 不再吃 mock 且不会被直接改成受保护 CMS 路由，收藏只在业务确认后进入 backend 完成标准
- 参考：本文档 8.5、8.6、6、7、7.1 模板 E
```

#### 不要现在派的窗口

```text
当前不要新开后台编码窗口处理：
- 餐饮：仍是未开域占位
- 分享/提现：已按分销模块排除
- 搜索热词/联想/历史：属于搜索配套能力，不是当前主交易路由 gap
```

### 7.3 群里直接发的超短同步口径

如果只需要一版群里同步，不再带大段背景，当前可以直接发下面这版：

```text
小程序 gap 比对当前结论：
1. 这轮没有新增后端 BFF 路由缺口。
2. 真正剩余 gap 只剩 4 类：
   - 券运行态和模板同源
   - 商城真实样本和支付参数
   - 售后/物流/评价这组页面级真实缺口
   - 票务后台一致性证据
3. P1 再排：成长值、园区导览、条件性收藏。
4. 不进本轮：餐饮、分销模块、搜索热词/联想/历史。
5. 派窗顺序建议：
   - 窗口1：券运行态
   - 窗口2：商城样本+支付
   - 窗口3：售后/物流/评价
   - 窗口4：票务一致性验证
   - 窗口5：成长值/园区导览/条件性收藏
```

### 7.3.1 窗口 5 群里直接发的超短派单口径

如果只需要把窗口 5 单独甩出去，不带整轮背景，当前可以直接发下面这版：

```text
窗口5先打 P1 能力：
1. 成长值：补 growth aggregate/records，复用现有 growthValue/levels/后台 growthRecords。
2. 园区导览：补公开适配读接口，不要直接复用受保护 /api/bff/purchase/resources 或 /api/bff/cms/resources/**。
3. 收藏：先等业务确认是否要求跨设备同步；没确认前不派后端实体。
4. 完成标准：
   - member-growth 两页不再吃本地常量
   - park-guide 不再吃 mock，且不会被静默改成登录态页
   - 收藏只有在业务确认同步后才进入 backend 完成标准
```

### 7.3.2 窗口 1 群里直接发的超短派单口径

```text
窗口1先打券运行态：
1. 修 profiles/lookup 500。
2. 用真实 memberNo + couponTemplateId 跑通 grant -> promotion_member_coupon -> member/coupons -> available。
3. 核对模板同源：target_scope/target_ids/scene_type/mutual_group_code/issueRules/validityType/refundReturnPolicy。
4. 证明 READY 发券任务是否真有 consumer；没有就补或收掉。
5. 完成标准：
   - 新发券和历史券都能在小程序看到
   - 可用券过滤和模板规则一致
   - READY 任务不再停在假闭环
```

### 7.3.3 窗口 2 群里直接发的超短派单口径

```text
窗口2先打商城样本和支付：
1. 准备 1 组真实 spuId + skuId + quantity，确认 published/onSale/channels=miniProgram。
2. 跑通 detail -> cart -> confirm -> create -> pay。
3. 确认 pay-service 返回真实 paymentParams，不再停在“支付参数缺失”。
4. 完成标准：
   - 商品详情、购物车、确认单、创建单、支付单都用真实样本跑通
   - paymentParams 非空且商城能真实拉起支付
```

### 7.3.4 窗口 3 群里直接发的超短派单口径

```text
窗口3先打售后/物流/评价：
1. 售后：补 member 侧列表/提交/进度，去掉 local-order 和本地 serviceNo。
2. 物流：补 member 侧详情；若保留按钮，再补 confirm-receive，去掉本地“已签收”假成功态。
3. 评价：补 review-meta、评价提交、商品评价列表；图片走 /api/bff/files/images。
4. 前置：前端先补 orderNo/itemId/spuId/aftersaleNo 等对象标识。
5. 完成标准：
   - aftersale/logistics/review 三组页面都不再走 resolveMockData
   - 会员侧真实读写链路闭环
```

### 7.3.5 窗口 4 群里直接发的超短派单口径

```text
窗口4先打票务一致性证据：
1. 拿 1 张真实已出票且已核销订单。
2. 对齐 4 处事实源：
   - 小程序订单详情
   - admin_ticket_instance
   - admin_ticket_instance_operation_log
   - park_order_fulfillment
3. 完成标准：
   - 四处状态和时间点能对齐到同一单
   - 能证明后台实例、核销流水、履约视图和前台详情一致
```

### 7.4 当前闭环状态看板

如果只想快速判断“现在还差什么、下一手该打哪里”，直接看这张状态板：

| 类别 | 当前状态 | 主责任模块 | 现在先做什么 | 闭环证据 |
| --- | --- | --- | --- | --- |
| 券运行态和模板同源 | 待运行态修复 | `admin-config`、`promotion`、`member-service` | 先打 `profiles/lookup`、发券执行、`promotion_member_coupon` 可见性、模板同源字段补齐 | 后台发券成功；小程序 `member/coupons/available` 同单可见且过滤正确 |
| 商城真实样本和支付参数 | 待真实样本/配置 | `order-service`、`pay-service`、`bff-service` | 先拿真实商品、SKU、库存、配送、优惠和支付商户配置，跑通 `confirm -> create -> pay` | 小程序真实商品可下单，返回真实 `paymentParams`，支付后订单流转正确 |
| 售后/物流/评价 | 待编码 | `member-service`、`order-service`、`bff-service` | 先补 member 侧页面真实接口，再去掉 `resolveMockData/local-order` 假闭环 | 三组页面都不再吃 mock，本地假成功态消失 |
| 票务后台一致性证据 | 待样本/待验证 | `admin-config`、测试验证 | 先拿 1 张真实已出票且已核销订单，对齐小程序和后台四处状态 | 订单详情、ticket instance、operation log、fulfillment 四处一致 |
| 成长值 | 待产品口径后编码 | `member-service`、`bff-service` | 先定规则文案来源，再补 `growth aggregate/records` | 成长值两页不再吃本地静态结构 |
| 园区导览 | 待公开口径后编码 | `bff-service`、CMS | 先定公开/登录口径，再做 CMS 适配页模型 | `park-guide` 不再吃 mock，返回 `title/imageSrc/sections[]` |
| 收藏 | 待业务确认 | `member-service`、`bff-service` | 先确认是否要跨设备同步，再决定是否补后端 | 若确认要同步，则收藏列表和 `favoriteCount` 联动一致 |
| 餐饮 | 范围外 | - | 当前不派后台编码窗口 | 维持未开域占位 |
| 分销模块（分享/提现） | 范围外 | - | 已按你的口径排除 | 不纳入本轮 gap |
| 搜索热词/联想/历史 | 后续配套能力 | `bff-service`、搜索配套 | 不是当前主交易阻塞项，后续单独收口 | 商品结果链路继续保持真实 BFF |

### 7.5 券运行态源码级最小修复清单

前面已经把券运行态压成“真实 gap”，这里再往下一层，直接落到当前源码里的最小修复点，避免后面继续泛讲“券有问题”。

| 断点 | 当前源码证据 | 最小修复动作 | 主责任模块 | 完成标准 |
| --- | --- | --- | --- | --- |
| 模板同源写入面过窄 | `MarketingAdminRepository.syncPromotionCouponTemplate(...)` 当前只同步 `sceneType/couponType/thresholdAmountCent/discountAmountCent/targetScope/mutualGroupCode/stackMode/holidayAvailable/issue-valid 时间/stock/perUserLimit/description`，且 `sceneType` 还会走 `firstListText(...)` 首项收口；`MarketingAdminMapper.upsertPromotionCouponTemplate` 也只写这批列 | 不再静默丢掉 `target_ids`、折扣率/封顶额、多场景、多目标等模板维度；要么补齐 `promotion_coupon_template` 写入面，要么在管理端保存阶段显式阻断当前 promotion 无法承接的模板配置 | `admin-config`、`promotion` | 后台模板与 `promotion_coupon_template` 同源后，不再发生“后台已配置但小程序看不到或过滤失真”的静默缩水 |
| 发券资产桥接依赖 `externalUserId` 且缺补偿 | `MarketingAdminRepository.syncPromotionMemberCoupon(...)` 在 `member.externalUserId()` 为空时直接 `return`；`CrmMemberRepository.syncPromotionMemberCoupon(...)` 同样只在 `userId` 存在时写 `promotion_member_coupon` | 发券执行时要么前置校验会员已具备 `externalUserId`，要么把“仅 CRM 表成功、promotion 资产未写”显式记失败并可补偿；同时补一条存量回填或重放方案，不能继续靠人工猜 | `admin-config`、`member-service`、`promotion` | 管理端发券成功后，小程序 `member/coupons` 和 `available` 同会员同单可见；历史券也有明确回填路径 |
| 大批量发券 `READY` 路径只有落库没有 consumer | `MarketingAdminRepository.executeIssueTask(...)` 在 `requiresWorker(...)` 分支只把任务置成 `READY`、写 `crm_coupon_issue_shard=PENDING` 和 flow log；当前全仓没看到消费 `crm_coupon_issue_task/shard/recipient` 的 `@XxlJob` 或 `@Scheduled` worker | 二选一：补真正的 worker 消费链路；或者在当前版本直接收紧后台能力，不允许进入 `READY` 假闭环，只保留同步小批量执行 | `admin-config`、`xxl-job-service` | 大批量任务不再停在 `READY/PENDING` 无人消费；后台 execute/retry 的最终状态和收件人明细可追 |
| 领券中心“券包”其实是单券模板伪装 | `PromotionCouponClaimRequest` 只收 `templateNo`，`PromotionCouponClaimResponse` 只回单张 `coupon`；`PromotionService.toPackageView(...)` 直接 `List.of(coupon)` 生成“券包” | 明确产品口径：要么承认当前只是“单券模板中心”并约束后台不要开真实多券包；要么补真实券包查询、领取入参、领取结果和前端类型面 | `promotion`、`admin-config`、前端契约 | 后台若配置真实多券包，不会再被静默压扁成单券 |
| 领券/可用券/退券规则只承接了窄口径 | `PromotionMemberCouponMapper.selectClaimableTemplateForUpdate` 当前只校验 `status/issue_start_at/issue_end_at/per_user_limit/stock`；`selectAvailableCoupons` 只按 `sceneType/amount/holiday/target_ids` 窄口径过滤；`refundReturnCoupons` 只按 `userId + orderNo + couponNos` 回退已使用券 | 把当前不能运行的规则分成两类处理：一类真正补进 promotion 运行态；另一类在管理端显式禁配或提示“当前小程序不承接”，不能继续静默失效 | `promotion`、`admin-config` | 小程序领券、可用券过滤、退款退券的行为与后台可配置项一致，不再出现“后台配了但运行时没生效” |
| `K币兑换` 入口和券域仍混用 | `CrmMemberRepository.lockKcoinItem(...)` 当前允许 `item_type IN ('EXCHANGE', 'COUPON')`；前面已确认领券中心 `K币兑换` tab 仍在读 `COUPON` 域 | 统一业务口径：要么兑换只认 `EXCHANGE`，前后端一起收紧；要么明确定义 `COUPON + pointsCost` 就是兑换商品，删掉双域并行 | `member-service`、前端契约、产品 | 兑换专区和领券中心 `K币兑换` 不再混用错域数据，运营也不需要双重维护 |

建议最小修复顺序也已经可以确定：

1. 先处理“静默错”的两类：模板同源缩水、发券资产桥接缺失。  
2. 再处理“假闭环”的一类：`READY` 任务无人消费。  
3. 再决定“域模型”问题：真实券包 vs 单券模板中心、`EXCHANGE` vs `COUPON`。  
4. 最后处理“配置可配但运行不生效”的规则口径，把支持项和禁配项彻底分开。

### 7.6 商城真实样本和支付参数源码级最小修复清单

前面已经把商城和支付这条线收敛成“待真实样本/配置”，这里继续往下压到当前源码里的最小修复点，避免后面继续泛讲“支付没起来”或“商城接口还没补完”。

| 断点 | 当前源码证据 | 最小修复动作 | 主责任模块 | 完成标准 |
| --- | --- | --- | --- | --- |
| 商城商品详情和下单都受真实发布/在售/渠道门槛约束 | `BffMallController.product(...)` 当前在 `visibleProduct(data)` 不通过时直接抛 `BFF_MALL_PRODUCT_NOT_AVAILABLE`；`OrderCatalogMapper.findMallItem(...)` 也硬性要求 `admin_mall_product.publish_status='published'`、`sale_status='onSale'`、`jsonb_exists(channels, 'miniProgram')`、`admin_mall_sku.sale_status='onSale'` | 先准备至少 1 个真实商城样本：商品已发布、在售、开放 `miniProgram` 渠道，且有可售 SKU；不要先补新接口 | 业务运营、`admin-config`、`bff-service` | `GET /api/bff/mall/products/{spuId}` 不再报 `BFF_MALL_PRODUCT_NOT_AVAILABLE`，小程序能正常进入商品详情 |
| 商城确认单/创建单还受真实 SKU、库存和渠道库存状态约束 | `UnifiedOrderService.prepareMall(...)` 当前直接走 `catalogMapper.findMallItem(...)`，查不到就抛 `ORDER_MALL_SKU_NOT_AVAILABLE`；`findMallItem(...)` 还要求库存记录 `ir.channel=channel`、`ir.sale_status='onSale'`，并按真实 `stock/sold/locked/safety` 计算可售库存 | 样本不仅要有商品，还要有同渠道库存记录、库存状态、可售数量；联调时必须用真实 `itemId/skuId/channel=MINI_PROGRAM` 跑 `confirm -> create` | 业务运营、`order-service` | 小程序同一真实 SKU 可以连续跑通 `POST /api/bff/orders/confirm` 和 `POST /api/bff/orders`，不再命中 `ORDER_MALL_SKU_NOT_AVAILABLE` |
| BFF `/orders/{orderNo}/pay` 到 pay-service `/prepay` 链路已经真实贯通，剩下不是缺支付路由 | `BffOrderController.pay(...)` 当前只允许 `PENDING_PAYMENT/PAYING` 订单发起支付，并把 `sceneType/amountCent/userUuid/channelOpenId/payerId` 全量传进 `payClient.prepay(...)`；`PayService.prepay(...)` 会落本地支付流水并回写 `paymentParams` | 不要再按“缺 `/pay` 接口”排查；先用真实未支付商城订单验证状态、场景和 payer 身份透传是否正确 | `bff-service`、`pay-service`、`order-service` | 真实商城待支付订单调用 `/api/bff/orders/{orderNo}/pay` 后，`pay-service` 能落 `payNo`，订单状态进入 `PAYING` |
| 真正能否返回 `paymentParams`，取决于 pay-service 配置完整性而不是前端兜底 | `WechatPaymentProvider.prepay(...)` 在 `useMock()` 关闭后会走 `assertConfigured(...)`；`assertConfigured(...)` 明确要求 `appId/mchId/merchantSerialNumber/apiV3Key/privateKey(privateKeyPath)` 全齐，否则直接抛 `WECHAT_PAY_CONFIG_MISSING`；`application.yml` 当前还默认 `PAY_MOCK_ENABLED=true` | 联调前先把 `PAY_MOCK_ENABLED=false`，并补齐当前实际要用场景的微信支付配置；不要先改前端 toast 文案或本地假支付 | `pay-service`、运行时配置 | 可支付商城订单调用 `/pay` 后，响应里稳定返回真实 `payment.prepay.paymentParams`，不再报 `WECHAT_PAY_CONFIG_MISSING` |
| 当前显式场景商户分流只覆盖了 `TICKET`，商城/酒店默认走全局商户 | `PayProperties.resolveWechat(sceneType)` 先取 `scenes.<SCENE>`，取不到就回退全局 `wechat`；`application.yml` 当前只显式配置了 `scenes.TICKET`，商城/酒店没有单独覆盖 | 如果商城/酒店需要独立商户，就补 `scenes.MALL` / `scenes.HOTEL`；如果不需要，就确认全局商户本身可用于商城/酒店场景 | `pay-service`、运行时配置 | 商城/酒店/票务各自命中预期商户号，支付日志和支付流水里的 `sceneType -> mchId` 对应关系清楚可核 |
| 小程序 checkout 对 `paymentParams` 是硬依赖，当前没有“可支付但前端自动兜底成功” | `pkg-order/pages/checkout`、`pkg-hotel/pages/checkout`、`pkg-ticket/pages/checkout` 当前都会在 `paymentParams/payParams` 为空时直接 toast `支付参数缺失，请稍后再试` 并返回 | 后端验收标准要改成“真实可支付订单必须给到 `paymentParams`”；不能再把“订单创建成功”或“前端还能继续点支付”当闭环 | `pay-service`、`bff-service`、测试验证 | 商城/酒店/票务 3 条 checkout 主链路对可支付订单都能直接拉起微信支付，不再停在 `支付参数缺失` |

建议最小修复顺序也已经可以确定：

1. 先准备 1 组真实商城商品/SKU/库存/渠道样本，把 `detail -> confirm -> create` 跑通。  
2. 再关闭 mock 支付并补齐微信支付配置，先保证可支付订单稳定返回 `paymentParams`。  
3. 再确认商城/酒店是否需要和票务分商户；需要就补 `scene` 级配置，不需要就固化全局商户口径。  
4. 最后再拿真实订单做端到端回归，把“支付成功后订单流转正确”补成闭环证据。

### 7.7 票务后台一致性证据源码级最小验证清单

票务这条线现在已经不是“缺后台接口”，而是“缺同单一致性证据”。这里直接把当前源码能查的 4 处事实源和最小验证动作钉死，后面不要再泛讲“后台看着差不多”。

| 断点 | 当前源码证据 | 最小验证动作 | 主责任模块 | 完成标准 |
| --- | --- | --- | --- | --- |
| 小程序订单详情已经把票务事实源落在 `park_order_fulfillment -> ticketVouchers` 上 | `UnifiedOrderService.loadOrder(...)` 会把 `ticketVouchers(row, requireTicketVoucherImage)` 放进 `OrderView`；`ticketVouchers(...)` 当前直接查 `lifecycleMapper.findFulfillments(orderNo, "TICKET", "ZHIYOUBAO")`，并把 `ticketCode/voucherCode/codeImage/qrImage/qrCodeUrl/ticketStatus/usedNum/totalNum` 归一到小程序详情 | 先拿 1 张真实已出票订单，记录小程序 `/api/bff/orders/{orderNo}` 返回的 `ticketVouchers[]`，至少保留 `ticketCode/voucherCode/ticketStatus/usedNum/totalNum` 这一组事实值 | `order-service`、测试验证 | 小程序订单详情能稳定看到真实票码和核销计数，不再停留在“页面有票务卡片但后台没同单证据” |
| 后台票码实例页已经支持按订单号直接追单 | `TicketAdminController.instances(...)` 暴露 `GET /api/admin-config/ticket/instances`；`TicketAdminRepository.instances(...)` 直接把 `orderNo` 透传到 `TicketAdminMapper.countTicketInstances/findTicketInstances`；`TicketInstanceFilters` 里明确有 `AND t.order_no ILIKE CONCAT('%', #{orderNo}, '%')` | 用同一张订单号查 `ticket/instances?orderNo=...`，确认至少能查到 1 条 `admin_ticket_instance`，并记录 `ticketNo/status/remainingUseTimes/usedTimes` | `admin-config`、测试验证 | 后台票码实例页能直接用 `orderNo` 追出同单票码，不需要人工再换 ticketNo 或商品维度猜测 |
| 后台票码实例详情已经内置操作流水，不需要额外拼接口 | `TicketAdminRepository.instance(ticketNo)` 调 `toTicketInstance(row, true)`；`toTicketInstance(..., true)` 会附带 `findTicketInstanceOperationLogs(ticketNo)` 的操作流水；`TicketAdminMapper.findTicketInstanceOperationLogs` 直接读 `admin_ticket_instance_operation_log` | 从上一步查到的 `ticketNo` 进入实例详情，核对 `operationLogs` 至少包含 `issue / resend / verify / void` 中实际发生过的动作，并记下最新 `afterStatus` | `admin-config`、测试验证 | 票码实例详情里的 `operationLogs` 能解释状态怎么变成当前值，不再只有静态 `status` |
| 后台票码核销流水页已经能按订单号或票码查 `verify` 操作日志 | `TicketAdminController.verifications(...)` 暴露 `GET /api/admin-config/ticket/verifications`；`TicketVerificationFilters` 当前固定 `WHERE l.operation_type = 'verify'`，并支持 `l.ticket_no`、`l.order_no`、`t.product_name` 关键字查询 | 用同单 `orderNo` 或 `ticketNo` 查 `ticket/verifications`，核对最近一条核销流水的 `beforeStatus/afterStatus/verifyPoint/operatedAt` | `admin-config`、测试验证 | 后台核销流水页能直接追到同单 verify 行为，且和实例详情里的最新核销动作一致 |
| 后台履约核销页已经把 `park_order_fulfillment` 映射成用户可读状态 | `OrderAdminController.ticketVerifications(...)` 暴露 `GET /api/admin-config/orders/fulfillment/ticket-verifications`；`OrderAdminMapper.TicketVerificationBase` 允许 `keyword` 命中 `f.fulfillment_no/voucher_code/vendor_order_no/o.order_no/contact`，并把 `refund_status + fulfillment_status` 映射成 `refunded/verified/exception/pending` | 用同一张 `orderNo` 查 `orders/fulfillment/ticket-verifications`，核对 `ticket_code/verification_status/refund_status/verified_at`；如果已退款或已核销，要确认状态映射符合真实履约 | `admin-config`、测试验证 | 履约核销页能用同单订单号直接看到票码和履约状态，不再只凭小程序前台判断“应该已经核销” |
| 剩余 gap 的本质是四处同单对账，而不是继续补接口 | 当前用户侧事实源在小程序 `ticketVouchers`，后台事实源分别在 `admin_ticket_instance`、`admin_ticket_instance_operation_log`、`park_order_fulfillment`；这 4 处路由都已存在 | 以 1 张真实已出票且已核销订单为样本，把 `订单详情 -> instances -> instance.operationLogs -> fulfillment ticket-verifications` 四处关键字段拉成并排证据 | 测试验证、业务样本、`admin-config`、`order-service` | 同单 4 处 `ticketCode/orderNo/status/usedNum(total)/refundStatus` 口径一致，才算票务后台一致性闭环；只查到某一页有数据不算完成 |

建议最小验证顺序也已经可以确定：

1. 先选 1 张真实已出票且最好已核销的票务订单，固定 `orderNo` 作为唯一追单主键。  
2. 先看小程序订单详情，锁定 `ticketVouchers` 里的 `ticketCode/voucherCode/ticketStatus/usedNum/totalNum`。  
3. 再到后台 `ticket/instances -> instance detail -> ticket/verifications -> fulfillment/ticket-verifications` 四处逐层对账。  
4. 最后把四处并排截图或导出字段，证明“前台详情、票码实例、操作流水、履约核销”是同一张票、同一状态流。

### 7.8 售后、物流、评价源码级最小修复清单

这三条线现在的剩余 gap 也已经不是“缺不缺一个路由”这么简单，而是“前端整页仍在 mock + 对象标识没传全 + 后端只有管理端审核/处理模型”。这里直接落当前源码里的最小修复点。

| 断点 | 当前源码证据 | 最小修复动作 | 主责任模块 | 完成标准 |
| --- | --- | --- | --- | --- |
| 售后 4 条页面 service 仍整组停留在本地 mock，售后上下文还优先读 `local-order` | `fetchAftersaleListData()`、`fetchAftersaleTypeData()`、`fetchAftersaleApplyData()`、`fetchAftersaleProgressData()` 当前全部 `resolveMockData(...)`；`resolveAftersaleOrder(...)` 先读 `getLocalOrder(orderId)`，`aftersale-progress` 还会本地拼 `serviceNo` | 不再把售后页理解成“已有 `/refunds` 再补几个字段”；直接补 member 侧售后列表、类型、提交、进度读写模型，同时前端传入真实 `orderNo/aftersaleNo/serviceNo`，去掉 `local-order` 和本地 `serviceNo` 假闭环 | `order-service`、`bff-service`、前端路由参数 | 售后列表、申请、进度 4 页都不再吃 `resolveMockData/local-order`，售后单号来自后端真实记录而不是本地拼接 |
| 现有 `/refunds` 只是订单详情页整单退款动作，不等于售后页已闭环 | `OrderController` 和 `BffOrderController` 当前用户侧售后相关真实动作只剩 `POST /orders/{orderNo}/refunds`；controller 检索没有 member 侧 `aftersale` 路由；而管理端只有 `/api/admin-config/orders/aftersales` 和 `/{id}/audit` | 售后页需要单独的 member 侧提交/进度/列表接口，底层可复用 `admin_order_aftersale` 这套后台数据源，但不能把管理端审核接口或整单退款按钮直接暴露给会员页 | `order-service`、`admin-config`、`bff-service` | “申请售后” 进入真实售后流程；“整单退款按钮” 只保留在订单详情单点动作，不再被误记成售后页闭环 |
| 物流页当前是纯本地详情 + 本地确认收货成功态，后端没有对应 member 侧路由 | `fetchLogisticsData()` 当前零入参直接 `resolveMockData(...)`；物流页 `handleConfirmReceive()` 只做本地 `setPageData(...已签收...) + toast`；后端当前只有管理端 `/api/admin-config/orders/logistics` 列表和 `PATCH /orders/logistics/{id}` 处理接口 | 至少补 `GET /api/bff/orders/{orderNo}/logistics` 的 member 侧读模型；如果保留“确认收货”按钮，再补用户态 `confirm-receive` 状态流转接口；前端必须把 `orderNo` 传进 service，并删除本地成功态 | `order-service`、`bff-service`、前端路由参数 | 物流详情来源于真实后端；确认收货只有在后端成功后才更新，不能再本地直接变成“已签收” |
| 评价创建页当前只保留本地图片、表单和成功 toast，连上传都没进真实链路 | `fetchReviewCreateData()` 纯 `resolveMockData(...)`；评价页 `chooseWechatImages(...)` 只保留本地临时路径，`handleSubmit()` 只做确认弹窗 + `评价已提交` toast；而后端实际已有 `POST /api/bff/files/images` 上传图片接口 | 补 member 侧 `review-meta` 与评价提交接口；前端先把图片上传到 `/api/bff/files/images`，再把真实图片 URL 和 `orderNo/itemId` 一起提交；不要再让“本地选图成功”冒充评价闭环 | `order-service`、`bff-service`、前端评价页 | 评价提交后能在后端落真实评价记录和图片 URL，不再只弹本地成功 toast |
| 评价列表当前还是 mock，且商品/订单对象标识没有传全 | `fetchReviewListData()` 纯 `resolveMockData(...)`；商品详情页 `navigateTo({ url: MINI_PACKAGE_ROUTES.orderReviewList })` 没带 `spuId/itemId`；订单首页 `shouldPassOrderId()` 也没把 `去评价` 算进去，`review-create` 当前拿不到 `orderId`；而管理端 `/api/admin-config/orders/reviews` 只适合审核，不是商品评价列表 | 增商品评价列表接口和评价元数据接口；前端商品详情跳评价列表必须带 `spuId/itemId`，订单“去评价”必须带 `orderNo/itemId`；不要拿管理端审核列表直接顶用户评价页 | `order-service`、`mall-service` 或 `order-service`、`bff-service`、前端路由参数 | 商品详情能打开真实商品评价列表；订单“去评价”能绑定到真实订单行项，而不是进一个无对象上下文的 mock 页 |

建议最小修复顺序也已经可以确定：

1. 先和前端一起补齐对象标识：`orderNo/itemId/spuId/aftersaleNo/serviceNo`。  
2. 再补 member 侧售后读写模型，因为它现在 mock 面最宽，而且 `local-order` 污染最重。  
3. 再补物流详情和确认收货，把本地“已签收”假成功态清掉。  
4. 最后补评价元数据、评价提交和商品评价列表；图片上传继续复用现成 `/api/bff/files/images`。

### 7.9 成长值、园区导览、条件性收藏源码级最小修复清单

这 3 条线当前都还没到“直接补一个列表接口”那么简单：成长值两页整组停在本地 mock，园区导览当前是公开页本地假数据，收藏则要先把“是不是必须跨设备同步”这个业务口径钉死。这里把最小修复点直接落到源码断点上。

| 断点 | 当前源码证据 | 最小修复动作 | 主责任模块 | 完成标准 |
| --- | --- | --- | --- | --- |
| 成长值两页当前整组停留在本地 mock，只复用了会员基础资料 | `fetchMemberGrowthData()` 当前直接 `resolveMockData(memberGrowthData)`，而两页页面真实都在消费 `levelRuleIntro/growthRuleSections/growthRecords`；现有 BFF `/api/bff/crm/center` 只回 `profile/levels/benefits`，`/api/bff/crm/profile` 只带 `growthValue/favoriteCount` 等摘要字段 | 不再把成长值理解成“把 `/crm/center` 多塞几个字段”；直接补 member 侧成长值聚合与流水出口，例如 `/api/bff/crm/growth`、`/api/bff/crm/growth/records`，把 `growthValue/levels` 与 `levelRuleIntro/growthRuleSections/growthRecords` 一起按页面模型聚合 | `member-service`、`bff-service` | `member-growth` 和 `member-growth-detail` 两页都不再吃 `resolveMockData(...)`，成长值规则和明细来自真实 BFF |
| 成长值底层数据并不是没有，只是还没通过 member 侧小程序模型暴露出来 | `CrmMemberRepository.loadProfile(...)` 当前已经回 `growthValue`、当前等级和 `favoriteCount`；`MemberAdminRepository.findGrowthRecords(...)`、`findGrowthRecordRowsByMemberNo(...)` 和 `MemberAdminService.growthRecords(...)` 也已经在后台侧读 `member growth record` 数据 | 优先复用现有成长值档案、等级规则和后台成长值流水，不要新造一套表；缺的是 member 侧聚合出口和页面字段翻译，不是底层数据源 | `member-service`、`admin-config`、`bff-service` | 后端能用同一会员样本同时解释“当前等级/成长值”和“成长值流水”，不再出现前台页靠静态数据、后台页另有真实流水的割裂 |
| 园区导览当前是公开页本地 mock，现成 CMS/BFF 路由既不是页面模型也不在公开白名单 | `fetchParkGuideData()` 当前纯 `resolveMockData(...)`；页面直接吃 `title/imageSrc/sections[]`，且 `usePageRuntime()` 没有 `loginRequired`；现有 `/api/bff/purchase/resources` 和 `/api/bff/cms/resources/{slotCode}` 返回的是 `CmsResourceSlotView`，而 `MiniProgramSecurityProperties.publicPaths` 当前也没有把这两组路由放进公开白名单 | 最薄做法不是直接拿 `/purchase/resources` 顶页面，而是补一个公开适配接口，把现有 `parkGuide` 内容资源翻成 `{title,imageSrc,sections[]}` 页面模型；如果业务接受改成登录态/静默 session，再单独明确行为变更 | `bff-service`、`admin-config`、业务内容配置 | `park-guide` 页不再吃 mock，且不会因为直接复用受保护 CMS 路由把当前公开页静默改成登录态页 |
| 园区导览内容域不是从零起表，后台已经有 `parkGuide` 内容类型可复用 | `AdminLegacyPlatformController` 当前把 `parkGuide` 放在 `CONTENT_RESOURCE_TYPES = Set.of(\"notice\", \"navigation\", \"parkGuide\")`；`AdminConfigClient` 也已能读 `/cms/resources/active`、`/cms/resources/{slotCode}` | 直接复用已有 CMS/系统配置内容源，新增的只是 BFF 适配层和公开口径，不要另外发明新的内容域 | `admin-config`、`bff-service` | 园区导览页面数据能回溯到已有内容配置源，而不是前端独立维护一套静态 JSON |
| 收藏当前只是登录态约束下的本地存储，和后端 `favoriteCount` 摘要彻底断链 | `fetchFavoritesData()`、`addMallFavoriteItem()` 当前只读写 `MINI_STORAGE_KEYS.mallFavorites`；收藏页虽然 `loginRequired=true`，但删除/筛选/分享都只操作本地列表；会员页 `metrics` 里 “商品收藏” 当前还是静态 `value: 0`，而 BFF `/api/bff/crm/profile` 只有 `favoriteCount` 摘要，没有明细和增删接口 | 先和业务钉死口径：如果收藏只做本机能力，就继续保留本地态并从本轮 backend gap 移出；如果要求跨设备同步或会员页收藏数联动，就补 member 侧收藏列表/新增/删除接口，并把会员页指标切到真实 `favoriteCount` | 业务口径、`member-service` 或 `mall-service`、`bff-service`、前端收藏页/会员页 | 只有在业务确认“跨设备同步或指标联动必需”后，收藏才算编码完成：收藏页、商品详情/购物车收藏动作、会员页收藏数都走真实后端；否则明确维持本地态，不再继续按 backend gap 追 |

建议最小修复顺序也已经可以确定：

1. 先把收藏口径钉死，确认它到底是不是本轮必须跨设备同步的真实需求。  
2. 再补成长值 member 侧聚合和流水出口，因为这条线当前整页都是 mock，且已有底层数据最容易复用。  
3. 再补园区导览公开适配接口，避免直接拿受保护 CMS 路由把页面行为改坏。  
4. 最后如果收藏被确认要同步，再补收藏列表/增删和会员页 `favoriteCount` 联动。

### 7.10 最终状态总览

如果现在不想再来回翻 `状态板 -> 派窗稿 -> 源码清单`，直接看这一页就够了。这里把剩余真实 gap 的状态、责任、首动作和可直接派的窗口压到一张表里。

| 类别 | 当前定性 | 是否缺新增 BFF 路由 | 当前主责任 | 第一优先动作 | 直接看哪段证据 | 当前可直接派的窗口 |
| --- | --- | --- | --- | --- | --- | --- |
| 券运行态和模板同源 | 真实 P0，运行态闭环未完成 | 否，主要是同源写入、资产桥接、任务消费和规则承接断点 | `admin-config`、`promotion`、`member-service` | 先修 `profiles/lookup` 500，再用真实 `memberNo + couponTemplateId` 跑通 `grant -> promotion_member_coupon -> member/coupons -> available` | `7.4`、`7.5`、窗口 1 短稿 | 窗口 1 |
| 商城真实样本和支付参数 | 真实 P0，缺真实样本和支付配置证据 | 否，BFF 到 pay-service 主链路已存在 | 业务样本、`order-service`、`pay-service`、`bff-service` | 先准备真实 `spuId + skuId + quantity` 样本，再跑 `detail -> cart -> confirm -> create -> pay` | `7.4`、`7.6`、窗口 2 短稿 | 窗口 2 |
| 售后 / 物流 / 评价 | 真实编码缺口，当前仍有 mock 和本地假闭环 | 是，主要缺 member 侧页面专用读写模型和 BFF 代理面 | `member-service`、`order-service`、`bff-service`、前端对象标识 | 先补 `orderNo/itemId/spuId/aftersaleNo/serviceNo` 等对象标识，再补售后读写模型 | `7.4`、`7.8`、窗口 3 短稿 | 窗口 3 |
| 票务后台一致性证据 | 不缺路由，缺同单四处对账证据 | 否 | `admin-config`、测试验证、真实票务样本 | 先固定 1 张真实已出票且已核销订单，依次对齐前台详情、票码实例、操作流水、履约核销 | `7.4`、`7.7`、窗口 4 短稿 | 窗口 4 |
| 成长值 | P1，整页仍是 mock，但底层数据可复用 | 是，缺 member 侧 `growth aggregate/records` 出口 | `member-service`、`bff-service` | 先按页面模型补 `growthValue/levels + levelRuleIntro/growthRuleSections/growthRecords` 聚合出口 | `7.4`、`7.9`、窗口 5 短稿 | 窗口 5 |
| 园区导览 | P1，公开页 mock，现成 CMS 路由模型和鉴权都不对 | 是，缺公开适配读接口 | `bff-service`、CMS 内容配置 | 先定公开口径，再做 `{title,imageSrc,sections[]}` 适配接口 | `7.4`、`7.9`、窗口 5 短稿 | 窗口 5 |
| 收藏 | 条件性 gap，先取决于业务是否要求跨设备同步 | 取决于业务口径；若要求同步则需要 | 业务口径、`member-service` 或 `mall-service`、`bff-service` | 先确认是否必须跨设备同步/会员页收藏数联动 | `7.4`、`7.9`、窗口 5 短稿 | 窗口 5，仅在业务确认同步后 |
| 餐饮 | 范围外，未开域占位 | 当前不看 | - | 不派后台编码窗口 | `7.4` 状态板 | 不开窗 |
| 分销模块（分享 / 提现） | 已按你的口径排除 | 当前不看 | - | 不纳入本轮 | `7.4` 状态板 | 不开窗 |
| 搜索热词 / 联想 / 历史 | 后续配套能力，不是主交易阻塞项 | 暂不作为当前主路由 gap | 搜索配套能力 | 先不派主窗口 | `7.4` 状态板 | 不开窗 |

一页结论直接收口成 3 句话：

1. 这轮已经没有新增 BFF 路由缺口，真正剩余的是运行态、页面专用能力和真实样本证据。  
2. 立即要开的只有 5 个窗口，顺序就是：券运行态 -> 商城样本与支付 -> 售后物流评价 -> 票务一致性 -> P1 能力。  
3. 餐饮、分销模块、搜索配套能力现在不要混进主战场，不再消耗后台编码窗口。

### 7.10.1 快速通自产码与商米核销新增断点

2026-06-19 再按“快速通不再调用智游宝产码，而是后端自产二维码并交给商米机器核销”的新口径复核源码，结论要单独钉死：

| 断点 | 当前源码证据 | 最小修复动作 | 主责任模块 | 完成标准 |
| --- | --- | --- | --- | --- |
| 快速通当前不能只把二维码内容换成本地生成，订单履约分支本身仍硬依赖智游宝 | `UnifiedOrderService.validateTicketZhiyoubaoGoodsCodes(...)` 和 `ticketSendCodeRequest(...)` 对全部 `sceneType=TICKET` 订单强校验 `zhiyoubaoGoodsCode/goodsCode/externalGoodsCode`；`fulfillTicket(...)` 固定插入 `vendor=ZHIYOUBAO` 的 `park_order_fulfillment`，随后必调 `thirdPartyService.sendZhiyoubaoCode(...)` | 先把快速通从“票务统一走智游宝”拆出来。至少要基于 `productType=fastPass`、`categorySection=fastPass` 或独立 `issueMode/fulfillmentMode` 增一条本地履约分支：不再校验 `zhiyoubaoGoodsCode`，改为本地生成 `ticketNo + qrCodePayload` 并直接落本地履约 | `order-service` | 快速通下单支付成功后，不再要求 `zhiyoubaoGoodsCode`，也不会再走智游宝出票；普通门票仍保留原智游宝链路 |
| 小程序订单详情当前只会回显智游宝票码，快速通本地票码就算落库也不会展示 | `ticketVouchers(...)` 当前只查 `findFulfillments(orderNo, "TICKET", "ZHIYOUBAO")`；`ticketVoucher(...)` 固定 `source=ZHIYOUBAO`，缺图时还会继续 `queryZhiyoubaoCodeImage(...)` | 扩 `ticketVouchers[]` 组装逻辑，至少支持 `LOCAL/SELF_QR/FAST_PASS` 这类本地票码来源，直接从本地 `voucher_payload/qrCodePayload` 回显，不再把快速通票码强行当智游宝票码查图 | `order-service`、`bff-service` | 快速通订单详情 `GET /api/bff/orders/{orderNo}` 能直接返回可核销的本地 `ticketVouchers[]`，不再报“智游宝未返回可用门票二维码” |
| `admin_ticket_instance` 虽然有 `qr_code_payload` 字段和人工核销接口，但当前订单链路没有把本地票码实例落进去 | 现有 `admin_ticket_instance` 表和 `qr_code_payload` 字段已建好，`TicketAdminRepository.manualVerify(...)` 也能按 `ticketNo/couponCode` 扣减次数并写 `verify` 流水；但当前仓库里没有任何 order-service 写 `admin_ticket_instance` 或 `admin_ticket_instance_operation_log(issue)` 的代码 | 在快速通本地履约分支里同步写 `admin_ticket_instance`、`admin_ticket_instance_operation_log(issue)`，把 `ticketNo/orderNo/productCode/skuId/visitDate/status=unused/qrCodePayload/channel=miniProgram` 一次落齐；不要等 admin 侧人工补录 | `order-service`、`admin-config` 或共享持久化层 | 支付成功后后台票码管理能立刻按 `orderNo/ticketNo` 查到快速通票码实例，且详情里能看到 `qrCodePayload` 和 `issue` 操作流水 |
| 商米 APK 当前不是票码核销器，而是 CRM 券/智游宝核销器 | APK `VerificationApi` 固定调用 `/api/bff/verifier/coupon-verifications/verify`；`VerificationRepository` 请求体只有 `couponCode + deviceNo`；BFF `BffCouponVerificationController` 和 `CouponVerificationService` 明确是 “CRM 券码核销 + thirdparty-service 转发智游宝/深大” 链路 | 商米端必须改。不能继续复用 `coupon-verifications` 这条 CRM/智游宝核销接口。至少要新增票码核销入口，例如 `/api/bff/verifier/ticket-verifications/verify`，底层进入 `admin_ticket_instance` 核销命令；APK 也要切到 ticket verifier 契约 | `bff-service`、`admin-config`、`hkp-verifier-app` | 商米核销快速通时，后端写的是票码实例和票码核销流水，不再污染 CRM 券核销表，也不再误走智游宝核销 |
| 商米记录页当前也不能直接复用后台 `/ticket/verifications` 列表 | `TicketAdminMapper.TicketVerificationFilters` 当前 `keyword` 只搜 `log_id/ticket_no/order_no/product_name`，不搜 `operator_name/verify_point/deviceNo`；而 APK 记录页当前是按 `deviceNo` 查询“本机核销记录” | 若商米要继续保留“本机核销记录”页，要么新增 `deviceNo` 过滤参数，要么补专门的 `GET /api/bff/verifier/ticket-verifications?deviceNo=...` 聚合接口，按设备号回最近核销记录 | `admin-config`、`bff-service` | 商米设备可以只看自己核销过的快速通票码，不需要在后台全量核销流水里做前端本地过滤 |
| 如果二维码 payload 真的要和智游宝一样是原始文本串，商米输入面也要一起评估 | APK 当前扫码页不是 Sunmi SDK 楔入，而是 ZXing `ScanContract()` 扫描后 `setText(result.contents)`；这条相机扫码链路能吞原始文本。但输入框 XML 仍限制 `android:digits="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"`，如果商米设备走键盘楔入模式，`< / + =` 等字符会被拦掉 | 后端优先让商米把“扫描到的原始 payload”整串提交给服务器解析，不要在 APK 本地拆格式；如果商米现场走键盘楔入或人工粘贴，还要同步放宽输入框字符限制 | `hkp-verifier-app`、`bff-service` | ZXing 相机扫码可直接提交完整 payload；若设备改为键盘楔入，也不会因为输入框字符集限制把二维码内容截断 |

这一条的最小改造结论已经可以直接收口成 4 句：

1. 快速通自产码不是“保留当前票务链路，只把二维码图片换成本地生成”这么小的改动。  
2. 当前 `sceneType=TICKET` 的下单校验、出票履约、订单详情票码回显都硬绑定智游宝，必须先拆出本地快速通履约分支。  
3. 商米 APK 当前也必须改，因为它现在只会打 CRM 券核销接口，不会核 `admin_ticket_instance`。  
4. 如果二维码内容要和智游宝原始 payload 一样，推荐让商米把整串原文直接交后端解析；只有在商米设备走键盘楔入时，才需要额外放开输入字符集。

## 复核证据

- 前端摘要：`/Users/zhangxinyun/Downloads/代码/hkp-admin/docs/codex/admin-api-requirements/mp-bff-requirements/route-api-map.md`
- 前端真实请求：`/Users/zhangxinyun/Downloads/代码/hkp-mp/src/core/services/bff-api.ts`、`core/request/index.ts`、`auth.ts`、`bff-order-api.ts`、`bff-mall-api.ts`、`bff-coupon-api.ts`、`bff-crm-api.ts`、`mini-program-ad.ts`、`pkg-ticket/services/purchase-api.ts`
- 前端 mock/本地态残留：`pkg-dining/services/**`、`pkg-ticket/services/park-guide.ts`、`pkg-order/services/aftersale-*.ts|logistics.ts|review-*.ts`、`pkg-member/services/member-growth.ts`、`pkg-mall/services/favorites.ts|search.ts`、`core/utils/wechat-actions.ts`；其中 `search.ts` 当前只剩 `hotKeywords/history` 本地态，商品结果链路已接真实 BFF；mall 主交易页里的 `mock-data` import 当前只是类型复用；地址管理已走真实 `bff-crm-address` 接口，本地仅保留成功后缓存；ticket 内容页当前已通过静默 `CSESSION` 读真实 `/api/bff/content/mini-program/**` 链路；hotel/ticket/order/coupon 页里的 `BaseEmpty` 大多只是无数据空态，不是整页占位；`share*.ts|withdraw*.ts` 仍在仓库里，但已按分销模块口径排除
- 后端路由：`hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/controller/**`
- 后端签名配置：`hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/security/MiniProgramSecurityProperties.java`
- 既有接口记录：
  - `release-records/frontend-api/mini-program-api.md`
  - `release-records/frontend-api/changes/2026-06-18-bff-mall-order-hotel-coupon-contract.md`
  - `release-records/frontend-api/changes/2026-06-18-bff-mall-cart-real-api.md`
  - `release-records/frontend-api/changes/2026-06-18-bff-mall-empty-state-hardening.md`

## 对后续工作的约束

- 不要再把 `route-api-map.md` 的摘要遗漏当成后端缺口重复补接口。
- 不要把商城主交易页里的 `mock-data` 类型引用，或地址管理里的本地缓存影子副本，误判成运行态 mock。
- 不要把 `BaseEmpty` 组件本身当成占位页证据；要先区分它到底是“真实空数据态”还是“整页准备中占位页”。
- 不要把票务内容页“不在 `publicPaths`”直接等价成未接真实接口；先确认它是否走了静默 `CSESSION` + 受保护内容接口链路。
- 后续优先处理后台发券执行 500、券资产可见性和真实商城/订单样本联调。
- 如果目标是“小程序全量去 mock”，后续派单范围必须显式覆盖餐饮、售后、评价、物流、成长值、园区导览、收藏和支付参数闭环；搜索结果链路已经是真实 BFF，后续若还要继续收口，重点只剩热词/联想词/跨设备历史这类服务端搜索配套能力。分享/提现已按分销模块口径排除。
- 真正该先派军令部补的小程序 BFF，不是所有 mock 页，而是：售后、评价、物流、会员成长值，以及业务确认后若要求登录态同步的收藏能力。
- 前端仓库若继续提交摘要文档，应把 `promotion/quote`、`mall/products/{spuId}`、`orders/{orderNo}/detail` 纳入页面级映射，避免后续重复误判。
