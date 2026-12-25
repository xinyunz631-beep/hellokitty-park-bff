# 小程序前端 API 全量清单

## 基线

- 基线日期：2026-06-09
- 来源模块：`hellokitty-park-bff-service`
- 来源代码：`src/main/java/com/example/hellokitty/bff/controller`
- 代码内 Path：`/api/bff/...`
- UAT 外部基础地址：`https://hellokitty-uat.yoursite.xin/bff`

外部访问 URL = UAT 外部基础地址 + 代码内 Path。

示例：

```text
https://hellokitty-uat.yoursite.xin/bff/api/bff/cms/resources
```

## 通用响应

所有业务接口外层统一为：

```json
{
  "success": true,
  "code": "OK",
  "message": "success",
  "data": {}
}
```

## 鉴权和签名

| 标记 | 含义 |
| --- | --- |
| 公开 | 不需要 `Authorization`，也不需要签名 |
| 登录 | 必须带 `Authorization: Bearer <accessToken>` |
| 登录+签名 | 必须带 `Authorization`，并附加签名 Header |

签名 Header 仅用于非公开的 `POST`、`PUT`、`PATCH`、`DELETE`：

- `X-Timestamp`：毫秒级 Unix 时间戳
- `X-Nonce`：随机串，服务端防重放
- `X-Body-Sha256`：请求体 SHA-256 小写十六进制摘要
- `X-Signature`：用登录返回的 `signSecret` 计算的 HMAC-SHA256

签名原文：

```text
METHOD
REQUEST_URI
QUERY_STRING
X-Timestamp
X-Nonce
X-Body-Sha256
```

说明：

- `REQUEST_URI` 以 BFF 实际收到的路径为准；当前代码内 Path 是 `/api/bff/...`，外部 `/bff` 是 UAT 网关前缀，如签名失败优先核对网关是否把该前缀转发进 BFF。
- `GET` 接口即使需要登录，也不需要签名。
- `POST /api/bff/auth/mini-program/login` 和 `POST /api/bff/auth/refresh` 是公开接口，不需要签名。
- `POST /api/bff/files/images` 是登录接口，但上传体为 `multipart/form-data`，只校验 `Authorization`，不要求 BFF 签名 Header。
- 截至 2026-06-08，除登录和刷新外，所有小程序 BFF 业务接口均需要登录校验；未携带 Token 返回 `401 AUTH_TOKEN_MISSING`。
- 截至 2026-06-18，BFF 小程序官方登录和手机号授权默认关闭 mock 身份；`MINI_PROGRAM_MOCK_ENABLED` 未显式配置时为 `false`。缺少 `WECHAT_MINI_APP_ID/WECHAT_MINI_APP_SECRET` 或支付宝对应密钥时，登录/手机号授权返回稳定业务错误 `MINI_PROGRAM_CONFIG_MISSING`，不再生成 `dev-*` 用户、`dev-session-key` 或 mock 手机号。
- 截至 2026-06-25，微信小程序登录支持由 Nacos 开关选择默认凭证；`hellokitty.security.mini-program.wechat.active-app=uat` 时默认走 UAT 小程序，配置为 `prod` 时默认走生产小程序，前端不需要为了环境切换传 `appId`。显式传入未配置 `appId` 返回 `MINI_PROGRAM_WECHAT_APP_NOT_CONFIGURED`，不会错用默认 secret。手机号授权沿用当前登录态里的 `appId`，微信 `stable_token` 缓存按 `appId` 隔离。
- 当前会员身份只由 BFF 根据 `Authorization` 解析，前端不得传 `userId`、`openId`、`externalUserId`、`memberNo`、`channelOpenId`、`payerId` 作为当前用户查询条件。
- accessToken 仅作为访问凭证，JWT payload 不包含微信 openId、支付宝 userId、会员号或手机号；前端不要解析 token 获取业务身份。
- `/api/member/**`、`/api/order/**`、`/api/promotion/**`、`/api/pay/**` 等内部服务路径不是小程序前端入口，外部访问由 BFF 返回 `404 BFF_ROUTE_NOT_FOUND`。

## 接口清单

### 登录鉴权

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| 登录 | POST | `/api/bff/auth/mini-program/login` | 公开 | `MiniProgramLoginRequest` | `AuthTokenResponse` | 微信 `wx.login` code 或支付宝 `my.getAuthCode` authCode 换 BFF Token |
| 登录 | POST | `/api/bff/auth/refresh` | 公开 | `TokenRefreshRequest` | `AuthTokenResponse` | 用 refreshToken 换新 accessToken、refreshToken、signSecret |
| 登录 | GET | `/api/bff/auth/member/status` | 登录 | 无 | `MiniProgramMemberStatusResponse` | 用当前 token 查询是否已有带手机号的会员资料；有手机号时额外回当前待展示新人礼 `newUserGift` |
| 登录 | POST | `/api/bff/auth/mini-program/phone/authorize` | 登录+签名 | `MiniProgramPhoneAuthorizeRequest` | `MiniProgramPhoneAuthorizeResponse` | 微信/支付宝授权手机号，成功后写入当前会员资料 `phone`；如果是本次刚注册/绑手机号，会同步触发新人礼并回 `newUserGift` |
| 登录 | POST | `/api/bff/auth/logout` | 登录+签名 | `LogoutRequest?` | `null` | 会员登出按钮调用本接口；退出当前小程序/BFF 登录态，可选同时失效 refreshToken |

### 基础聚合

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| 基础 | GET | `/api/bff/modules` | 登录 | 无 | `Map<String,Object>` | 聚合业务模块状态 |

### 内容和购票

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| 购票 | GET | `/api/bff/purchase/menus` | 登录 | query `sceneType=TICKET` | `List<PurchaseMenuItemView>` | 购票列表，2026-06-07 起恢复登录校验；`TICKET` 场景由票务商品映射，返回 `productType/categorySection/publishStatus`；套餐项新增 `packageItems[]`，子项含 `itemNo/itemType/itemTypeText/itemName/quantity/unitOriginalPriceCent/unitSettlePriceCent/gift/giftText/includes/itemDetails`，赠品 `gift=true`、`giftText=赠品`、结算价 0；`itemDetails` 按分类展示餐饮/券明细，详见 [2026-08-25 小程序套餐子项餐饮明细和券明细](changes/2026-08-25-mp-package-item-details.md) |
| 购票 | GET | `/api/bff/purchase/menus/{menuNo}` | 登录 | path `menuNo` | `PurchaseMenuItemView` | 购票详情，2026-06-07 起恢复登录校验；票务商品详情返回 `productType/categorySection/publishStatus` 和同上结构的套餐 `packageItems[]` |
| 购票 | GET | `/api/bff/purchase/resources` | 登录 | query `sceneType=TICKET`, `pageCode=PURCHASE_HOME` | `List<CmsResourceSlotView>` | 购票页资源位，2026-06-07 起恢复登录校验 |
| 小程序广告 | GET | `/api/bff/content/mini-program/ads` | 公开 | query `pagecode=index`，兼容 `pageCode=index` | `Map<String, List<BffMiniProgramAdConfigView>>` | 小程序页面广告聚合，`data` 直接返回 `slotCode -> ads[]` 的资源位 map，只返回启用且在有效期内的数据 |
| 小程序广告 | GET | `/api/bff/content/mini-program/slots/{slotCode}/ads` | 公开 | path `slotCode=index_hot_project` | `Map<String, List<BffMiniProgramAdConfigView>>` | 按资源位直接查询可见广告；`data` 固定返回 `{slotCode: ads[]}`，适用于“热玩项目查看更多”等列表页 |
| 小程序广告 | GET | `/api/bff/content/mini-program/ads/{id}` | 公开 | path `id=ad.id/adNo/detailAdNo` | `BffMiniProgramAdConfigDetailView` | 单个小程序广告详情，返回统一 C 端 DTO；不可见广告返回稳定业务错误 |
| 园区导览 | GET | `/api/bff/content/mini-program/park-guide` | 公开 | 无 | `ParkGuidePageView` | 读取后台 `parkGuide` 内容配置，返回 `title/imageSrc/description/sections[]`；`imageSrc` 是页面主地图，`sections[]` 只返回服务分区、服务点或带业务 query 的导览入口，不包含主地图自身；用于票务“乐园导览”页，不复用受保护购票资源位接口 |
| CMS | GET | `/api/bff/cms/resources` | 登录 | query `sceneType=TICKET`, `pageCode=PURCHASE_HOME` | `List<CmsResourceSlotView>` | CMS 资源位列表，2026-06-06 起必须登录 |
| CMS | GET | `/api/bff/cms/resources/{slotCode}` | 登录 | path `slotCode` | `CmsResourceSlotView` | 单个 CMS 资源位，2026-06-06 起必须登录 |

### 票务 BFF

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| 票务 | GET | `/api/bff/tickets/products` | 登录 | query `keyword?`, `productType?`, `categorySection?`, `visitDate?`, `page/current=1`, `size/pageSize=20` | `PageResult<BffTicketProductView>` | 查询小程序可见票务商品，返回后台 `draft/pendingReview/published` 且 `channels` 包含 `miniProgram` 的商品；`visitDate` 不传按服务端当天处理；`visitDate` 早于服务端今天（Asia/Shanghai）时直接返回空列表；只有 `visitDate=服务端当天` 且当前时间不在商品 `dailySaleStartTime-dailySaleEndTime` 内时过滤该商品；`visitDate` 为明天或后续日期时不因当前时间段过滤；商品 `saleStartAt/saleEndAt` 售卖期仍按服务端当前时间过滤；列表按管理端编排的 `sortOrder ASC, updatedAt DESC, id ASC` 稳定排序；每个商品返回非空 `classifyName`（来自票务商品持久化分类名称，禁止按枚举翻译）以及 `displaySection={key,title,sortOrder,badge}`（`title` 与 `classifyName` 完全一致）；未带当日票标记的 `night` 提前票仅未来日期可见、可下单，今天不可售；单商品和批量日历同步此日期限制。列表按 `visitDate` 对 combo `dayMode` 分流：`badgeText=当日票`/`sameDay`/`combo+dayMode=sameDay` 仅当天可见，`combo+dayMode=doubleDay` 与成人预售票一致仅非当天可见；`productType=doubleDay` 表示双日票，`productType=fastPass` 表示快速通，`productType=mascot` 表示明星见面会并返回独立 `mascot` Tab 分区；`productType=package` 表示跨业态套餐，独立 `displaySection.key=package`、`title` 复制 `classifyName`（种子「套餐」）、`sortOrder=15`（在 combo=10 与 ticket=20 之间）；`visitDate` 为服务端当天时列表过滤掉 `package`，批量日历当天返回 `saleStatus=NOT_SALEABLE`、`restrictionReason=需提前一天购买`；套餐不要复用 `combo`；响应包含 `dailySaleStartTime/dailySaleEndTime/entryTimeText/fulfillmentType/realNameRequired/requiredFields/travelerSlotMode/verificationMethods/entryMethods/cardRule`；套餐列表项的 `packageItems[]`/`packageInfo.items[]` 含 `unitOriginalPriceCent/unitSettlePriceCent/gift/giftText` |
| 票务 | GET | `/api/bff/tickets/products/{productCode}` | 登录 | path `productCode` | `BffTicketProductView` | 查询票务商品详情，返回票种、实名、核验、每日售卖时间、入园时间、履约类型、年卡规则、退改字段、非空 `classifyName` 和非空 `displaySection`；`productType=package` 时额外返回 `packageItems[]`/`packageInfo`；子项新增 `unitOriginalPriceCent/unitSettlePriceCent/gift/giftText`，赠品 `gift=true`、`giftText=赠品`、结算价 0；该接口无 `visitDate`，不按每日售卖时间过滤 |
| 票务 | GET | `/api/bff/tickets/packages/{productCode}` | 登录 | path `productCode`，query `visitDate?` | `BffTicketProductView` | 跨业态套餐专用详情；`productType` 必须为 `package`，否则 `BFF_TICKET_PACKAGE_NOT_FOUND`；返回套餐 `packageItems[]` 与 `packageInfo`；家庭套餐现网 6 子项，不要写死 7 项（售价/原价/渠道/截止日期/提前 1 天购买/不可部分退/售罄标记）；子项同样回传 `unitOriginalPriceCent/unitSettlePriceCent/gift/giftText`；登录 GET，不签名 |
| 票务 | GET | `/api/bff/tickets/products/{productCode}/calendar` | 登录 | query `skuId?`, `startDate?`, `endDate?`, `page/current=1`, `size/pageSize=30` | `PageResult<BffTicketInventoryDayView>` | 查询指定商品库存日历；`draft/pendingReview` 商品返回空分页，`published` 商品只返回 `onSale` 日历行；只有返回日期等于服务端当天且当前时间不在每日售卖窗口内时，当天日历行会被过滤，未来游玩日不受当前时间段影响 |
| 票务 | POST | `/api/bff/tickets/products/calendar-batch` | 登录 | `{ "channel": "MINI_PROGRAM", "productCodes": ["TICKET_001", "TICKET_002"], "startDate": "2026-06-21", "endDate": "2026-06-22", "visitDate": "2026-06-21", "includeSkuInventory": true }` | `BffTicketCalendarBatchResponse` | 门票预定页批量库存日历摘要；一次返回多个商品的日期级 `minPriceCent/availableStock/saleStatus/restrictionReason`，消灭跨商品 `products + N * calendar`；`includeSkuInventory=true` 时，`days[].skuInventories[]` 返回每个 SKU 当天 `skuId/variantCode/priceCent/totalStock/soldStock/lockedStock/availableStock/publishStatus/saleStatus/restrictionReason/timeSlot`，用于多票种商品首屏准确展示非最低价 SKU 当天价；不传该字段时保持旧摘要响应；`days[].date` 早于服务端今天时强制 `saleStatus=NOT_SALEABLE`、SKU `saleStatus=closed`、`restrictionReason=游玩日期不能早于今天`；只有 `days[].date` 等于服务端当天且当前时间不在商品每日售卖窗口内时，该商品当天返回 `status=NOT_SALEABLE`、`days=[]` 或移除当天行；未来游玩日不受当前时间段影响；该 POST 为登录态只读接口，不要求 `X-Timestamp/X-Nonce/X-Body-Sha256/X-Signature` |
| 票务 | GET | `/api/bff/tickets/booking-window` | 登录 | 无查询参数（默认 `miniProgram` 渠道、`Asia/Shanghai` 时区） | `BookingWindowView` | 门票预订页动态售卖窗口；按已发布小程序门票有效 `visitStartAt/visitEndAt`、`saleStartAt/saleEndAt`、非黑名单日、特殊票种分流与实时扣除锁表占用后的可售库存最远日动态下发 `{ today, startDate, endDate, availableDays, maxSaleableDate }`（保底 60 天、上限 180 天）；登录 GET，不签名 |
| 票务 | POST | `/api/bff/tickets/checkout/available-dates` | 登录 | `{ "items": [{ "productCode": "...", "skuId?": "...", "variantCode?": "...", "quantity": 2 }], "startDate?": "YYYY-MM-DD", "endDate?": "YYYY-MM-DD" }` | `CheckoutAvailableDatesResponse` | 结算页按已加购票品（1～20 项，同品同 SKU 自动合并数量，缺省 `skuId` 按当日最低价可售 SKU 匹配）一次批量反查区间内每日交集可售状态、券前票面汇总价 `totalPriceCent`、`minAvailableStock`、`reason` 及逐项 `items[]` 单价/余票；跨度上限 180 天，不合成未落库日期，校验口径与 `UnifiedOrderService.prepareTicket` 对齐（`当日票` 优先于 `doubleDay`，并支持 `10943↔10940`、`10944↔10941`、`10945↔10942` 跨日自动配对返回当日实际生效 `productCode/skuId`）；该 POST 为登录态只读接口，已加入免签名白名单，不要求 `X-Timestamp/X-Nonce/X-Body-Sha256/X-Signature` |
| 票务 | POST | `/api/bff/tickets/quote` | 登录+签名 | `{ "visitDate": "2026-06-20", "items": [{ "productCode": "...", "skuId": "...", "variantCode": "...", "visitDate": "...", "quantity": 1 }] }` | `BffTicketQuoteResponse` | 基于后台商品 SKU 和库存实时计算票务小计；只有 `visitDate` 等于服务端当天且当前时间不在后台配置的 `dailySaleStartTime-dailySaleEndTime` 内时返回 `BFF_TICKET_DAILY_SALE_TIME_CLOSED`；未来游玩日不因当前时间段被拦截；优惠、订单锁库存和票码实例不在本接口内 mock |
| 年卡 | GET | `/api/bff/members/annual-cards` | 登录 | query `status?`, `page/current=1`, `size/pageSize=20` | `{ list[], total, statusCounts }` | 查询当前 token 会员的年卡资产；后端按登录态注入会员身份，前端不得传 `memberNo/openId/externalUserId`；BFF 到 admin-config 的内部只读转发不要求控制台登录令牌 |
| 年卡 | GET | `/api/bff/members/annual-cards/{cardId}` | 登录 | path `cardId/cardNo/orderItemNo` | `AnnualCardAsset` | 查询当前会员年卡详情，返回商品、持有人、有效期、激活、入园方式、使用说明和订单字段；非本人年卡返回稳定业务错误；BFF 到 admin-config 的内部只读转发不要求控制台登录令牌 |

### 文件上传

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| 文件 | POST | `/api/bff/files/images` | 登录 | `multipart/form-data`，part 名称 `file` | `BffImageUploadResponse` | 上传 JPEG、PNG、GIF、WebP 图片，最大 10MB，只返回图片 URL |

### 商米票码核销

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| 商米核销 | POST | `/api/bff/verifier/auth/login` | 公开 | `{ username, password }` | `BffVerifierTokenResponse` | 核销员账号密码登录，返回 `accessToken`；账号需拥有启用的 `VERIFIER_OPERATOR` 角色 |
| 商米核销 | GET | `/api/bff/verifier/app/config` | 公开 | query `versionCode`, `versionName`, `deviceNo` | `VerifierAppConfigResponse` | APK 更新配置和 BFF 基础地址下发 |
| 商米核销 | POST | `/api/bff/verifier/ticket-verifications/verify` | Bearer 核销 Token | `BffVerifyCouponRequest`，字段 `couponCode/deviceNo` | `BffTicketVerificationResponse` | 需先登录；BFF 将操作员写为 `{username}@{deviceNo}` 后转发 order-service 本地票码核销；响应保留核销操作状态并新增当前有效状态 |
| 商米核销 | GET | `/api/bff/verifier/ticket-verifications` | Bearer 核销 Token | query `deviceNo`, `verificationDate?=YYYY-MM-DD`, `page=1`, `pageSize=100` | `List<BffTicketVerificationResponse>` | 按设备号和单日查询快速通票码核销记录；未传日期默认上海时区当天；`status` 保留核销操作结果，`effectiveStatus` 返回结合票码履约和订单退款后的当前状态 |
| 商米核销 | POST | `/api/bff/verifier/coupon-verifications/verify` | Bearer 核销 Token | `BffVerifyCouponRequest` | `BffCouponVerificationResponse` | 需先登录；CRM 券码核销，操作员写为 `{username}@{deviceNo}` |
| 商米核销 | GET | `/api/bff/verifier/coupon-verifications` | Bearer 核销 Token | query `deviceNo`, `page=1`, `pageSize=100` | `List<BffCouponVerificationResponse>` | 按设备号查询 CRM 券码核销记录 |

### 会员 CRM

等级展示采用成长值等级与最近有效人工调级的较高等级；注册初始化不构成人工等级下限。无人工调级时仍按成长值升降级。详见 [2026-09-13 等级修复记录](changes/2026-09-13-member-manual-level-floor.md)。

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| CRM | GET | `/api/bff/crm/center` | 登录 | 无 | `BffCrmMemberCenterView` | 会员中心顶部资料、等级、权益；BFF 从 token 获取当前会员；`LEGACY_` 迁移会员以已入库的老系统等级为准，不会因迁移成长值低于新门槛被查询降级；`profile.favoriteCount` 优先覆盖成当前 token 用户真实收藏列表 `FavoritesData.totalCount`，来源为 member-service 收藏事实链路而不是 CRM 旧统计值；`profile` 新增 `memberSchemeId/memberSchemeName/pointsBalance`，`levels/benefits` 会按当前会员方案范围收窄 |
| CRM | GET | `/api/bff/crm/profile` | 登录 | 无 | `BffCrmMemberProfileView` | 会员资料；不返回 openId/userId/memberNo；`LEGACY_` 迁移会员返回已入库的老系统等级，查询不再按成长值向下覆盖 `levelCode`；`favoriteCount` 优先覆盖成当前 token 用户真实收藏列表 `FavoritesData.totalCount`，来源为 member-service 收藏事实链路而不是 CRM 旧统计值；新增 `memberSchemeId/memberSchemeName/pointsBalance` |
| CRM | GET | `/api/bff/crm/growth` | 登录 | 无 | `CrmMemberGrowthView` | 成长值首页真实聚合；商城、酒店、门票订单支付成功按实付金额 `1 元 = 1 成长值` 写入 `increase`，不新增 K 币/points；订单退款成功写入 `decrease` 并扣减该订单已入账的成长值，历史订单若曾入账 points 会按原记录扣减 |
| CRM | GET | `/api/bff/crm/growth/records` | 登录 | 无 | `List<CrmMemberGrowthRecordView>` | 成长值明细读取 `admin_member_growth_record`；新订单支付流水 `pointsValue=0`，退款扣减流水以负数成长值和 `decrease` 方向返回 |
| CRM | POST | `/api/bff/crm/profile` | 登录+签名 | `CrmMemberProfileUpdateRequest` | `BffCrmMemberProfileView` | 保存会员资料；当前会员由 token 决定 |
| CRM | GET | `/api/bff/crm/addresses` | 登录 | 无 | `List<BffCrmMemberAddressView>` | 地址列表；不返回 memberNo |
| CRM | POST | `/api/bff/crm/addresses` | 登录+签名 | `CrmMemberAddressUpdateRequest` | `BffCrmMemberAddressView` | 新增或编辑地址 |
| CRM | POST | `/api/bff/crm/addresses/delete` | 登录+签名 | `{ "addressNo": "..." }` | `null` | 逻辑删除地址 |
| CRM | POST | `/api/bff/crm/addresses/default` | 登录+签名 | `{ "addressNo": "..." }` | `BffCrmMemberAddressView` | 设置默认地址 |
| CRM | GET | `/api/bff/crm/member-code` | 登录 | 无 | `BffCrmMemberCodeView` | 会员码；`qrContent` 为 `MEMBER_CODE_TOKEN:*` 动态展示令牌，按 30 秒时间片轮换；不返回 memberNo/legacyMemberNo |
| CRM | POST | `/api/bff/crm/legacy-bind` | 登录+签名 | `{ "code": "微信 getPhoneNumber 返回的动态 code" }` | `BffCrmLegacyMemberBindView` | 绑定老会员；BFF 服务端用 code 换取手机号后绑定，不返回 memberNo/legacyMemberNo。手机号已是当前会员时成功返回 `bound=true`、`message=已绑定当前会员`；查不到会员返回 `CRM_LEGACY_MEMBER_NOT_FOUND` |
| 会员券 | GET | `/api/bff/member/coupons` | 登录 | query `sceneType?`, `status?`, `page?`, `size?` | `PromotionMemberCouponsResponse` | 查询当前 token 用户券资产；不传 `status` 时默认按 `AVAILABLE` 返回可用券列表，显式传 `LOCKED/USED/EXPIRED/VOIDED/RETURNED/FROZEN/DISABLED` 时返回对应状态，`statusCounts` 仍按当前用户全量券资产汇总；响应同时保留 `coupons` 并新增 `list/total/page/size/hasMore`；券项包含 `source/sourceName/packageNo/refundReturnStatus`，折扣券同时返回 `discountPercent/maxDiscountCent`；后台发券、券包赠送和 K 币兑换生成的同一 `couponNo` 会同步到本查询面；历史 CRM 券若缺失在 `promotion_member_coupon`，promotion 会在读前按当前 token 用户懒同步；若后台券模板配置 `validityType=afterClaim`，会员券回显 `validStartAt/validEndAt` 按实际领取时刻和 `validDaysAfterClaim` 计算，不再静默回落到模板固定时间窗；不接收 `memberNo/openId/phone/externalUserId/userId` |
| 会员券 | GET | `/api/bff/member/coupons/{couponNo}` | 登录 | path `couponNo` | `PromotionCouponAssetView` | 查询当前 token 用户的单张券详情；BFF 从登录态派生 `externalUserId/userId`，前端不得传 `memberNo/openId/phone/externalUserId/userId`；promotion 查询前会执行与列表一致的历史 CRM 券懒同步，并按 `userId + couponNo` 隔离，能返回 `AVAILABLE/LOCKED/USED/EXPIRED/VOIDED/RETURNED/FROZEN/DISABLED` 等状态的同一券项字段；其它会员券号或不存在返回 `BFF_MEMBER_COUPON_NOT_FOUND`；会员退出态返回 `BFF_MEMBER_LOGGED_OUT`；GET 登录接口不需要 HMAC 签名；响应 `data` 新增券模板同源四项展示配置 `usageThresholdText/applicableScopeText/claimSourceText/usageInstructionHtml`（优惠券详情"优惠信息"四项；缺失/空串代表未配置，前端展示"暂无说明"；`usageInstructionHtml` 为服务端保存的安全富文本正文，直接喂 `MemberRichText.nodes`；文案随模板最新配置返回，已发放/已使用/已过期券同样生效；实际领取流水仍是 `source/sourceName`，勿与 `claimSourceText` 混用） |
| 会员券 | GET | `/api/bff/member/coupon-packages` | 登录 | query `sceneType?` | `PromotionCouponPackagesResponse` | 查询当前 token 用户已拥有的真实券包实例；`packages[]` 按 `packageNo` 聚合后台券包赠送、CRM 历史券懒同步和 promotion 同源券资产，返回 `packageId/packageStatus/packageItems[].couponNo`；旧领券中心可领取模板包移到 `claimablePackages[]` |
| 会员券 | GET | `/api/bff/member/new-user-gift` | 登录 | 无 | `MiniProgramNewUserGiftView \| null` | 查询当前 token 用户待展示新人礼；没有待展示记录时返回 `null` |
| 会员券 | POST | `/api/bff/member/new-user-gift/{activityId}/confirm` | 登录+签名 | `{ "recordId": "...", "action": "shown\|confirmed\|closed" }` | `{ popupStatus, confirmedAt? }` | 回写新人礼弹窗状态；当前用户身份由 token 推导，不接收 `memberNo` |
| 订阅消息 | GET | `/api/bff/member/subscribe-messages/quota` | 登录 | query `templateId?`, `templateIds?`（至少传一个，支持逗号分隔或多参，最多 20 个） | `CrmMemberSubscribeQuotaView` | 按 `templateId` 检查当前 token 用户是否还有微信一次性订阅消息可用次数；BFF 从登录态推导 `(platform, appId, openId)`，不接受前端传 `memberNo/openId/externalUserId`；单个查询时顶层返回 `templateId/hasQuota/remainingCount`，批量查询时 `templateId=null`、`hasQuota` 表示全部模板均 `> 0`、逐项结果在 `items[]`；未订阅过的模板返回 `hasQuota=false/remainingCount=0`；详见 [2026-11-26 订阅消息可用次数接口](changes/2026-11-26-member-subscribe-message-quota.md) |
| 订阅消息 | POST | `/api/bff/member/subscribe-messages/quota/increment` | 登录+签名 | `{ "templateId?": "...", "templateIds?": ["..."], "delta?": 1 }`（`templateId` 与 `templateIds` 至少传一个，`delta` 默认 `1`，范围 `1..10`） | `CrmMemberSubscribeQuotaView` | 小程序 `requestSubscribeMessage` 授权成功后上报对应 `templateId` 次数 `+1`（支持一次批量上报多个 `accept` 模板）；服务端原子累加并返回最新 `hasQuota/remainingCount/items[]`；`thirdparty-service` 真实发送成功（`errcode=0`）后自动扣减 `1` 次，微信返回 `43101` 时自动将本地剩余次数清零；详见 [2026-11-26 订阅消息可用次数接口](changes/2026-11-26-member-subscribe-message-quota.md) |

### CRM 会员功能入口

兑换专区列表及共享入口详情直接读取数据库最新配置，不使用 Redis 缓存。下架和库存变动在下次查询体现，详见 [2026-09-14 变更记录](changes/2026-09-14-crm-exchange-no-cache.md)。

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| CRM 入口 | GET | `/api/bff/crm/entries/mall` | 登录 | 无 | `List<CrmEntryConfigItemView>` | 官方商城入口 |
| CRM 入口 | GET | `/api/bff/crm/entries/coupons` | 登录 | 无 | `List<CrmEntryConfigItemView>` | 领券中心；券类入口会显式返回 `templateNo/couponTemplateId/couponQuantity`，前端不用再只靠 `extraPayload` 猜动作字段 |
| CRM 入口 | GET | `/api/bff/crm/entries/exchanges` | 登录 | 无 | `List<CrmEntryConfigItemView>` | 兑换专区；兑换类入口会显式返回 `couponTemplateId/exchangeCode/couponQuantity`，前端可直接衔接兑换详情或受控诊断；2026-06-19 起，`POST /api/bff/member/kcoin/exchanges` 只接受来自 `EXCHANGE` 域的兑换商品，不能再把 `COUPON` 域入口混当 K 币兑换商品 |
| CRM 入口 | GET | `/api/bff/crm/entries/hotels` | 登录 | 无 | `List<CrmEntryConfigItemView>` | 酒店服务 |
| CRM 入口 | GET | `/api/bff/crm/entries/services` | 登录 | 无 | `List<CrmEntryConfigItemView>` | 服务工具 |
| CRM 入口 | GET | `/api/bff/crm/entries/items/{itemNo}` | 登录 | path `itemNo` | `CrmEntryConfigItemView` | 会员功能入口配置详情；券类/兑换类详情同样显式返回 `templateNo/couponTemplateId/exchangeCode/couponQuantity` |

### 酒店 BFF

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| 酒店 | GET | `/api/bff/hotels` | 登录 | query `keyword?`, `page/current?`, `size/pageSize?` | `PageResult<BffHotelProfileView>` | 小程序酒店首页列表，只返回后台已发布酒店资料 |
| 酒店 | GET | `/api/bff/hotels/{hotelId}` | 登录 | path `hotelId` | `BffHotelDetailResponse` | 酒店详情，返回酒店资料和可售房型价规 |
| 酒店 | GET | `/api/bff/hotels/{hotelId}/rooms` | 登录 | path `hotelId`, query `checkInDate?`, `checkOutDate?` | `List<BffHotelRoomView>` | 酒店房型和可售价规；传入入住/离店日期时按房态可售库存过滤价规，确认单仍会二次校验价格库存 |
| 酒店 | GET | `/api/bff/hotels/{hotelId}/inventory` | 登录 | path `hotelId`, query `roomTypeId?`, `ratePlanId?`, `startDate?`, `endDate?`, `page/current?`, `size/pageSize?` | `PageResult<BffHotelInventoryDayView>` | 酒店房态库存日历，用于选房前展示可售库存 |

### 商城 BFF

2026-06-20 起，商城首页、分类、商品列表、推荐位和可用赠品等展示类读接口统一改走 `admin-config` 内部公开别名 `/api/admin-config/mini-program/mall/**`，并在 BFF 侧统一做 `published/onSale/miniProgram` 过滤与 `MallRuntimeSanitizer` 脏值净化。商城源无响应或返回非成功时，BFF 不再静默降级空数组，而是直接返回稳定业务错误 `BFF_MALL_SOURCE_UNAVAILABLE`；商品详情、收藏、加购、更新数量仍严格校验真实商品/SKU 可售状态。

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| 商城 | GET | `/api/bff/mall/home` | 登录 | 无 | `Map<String,Object>` | 聚合后台已发布、在售且 `channels` 包含 `miniProgram` 的分类、推荐位、商品和赠品规则；不返回 mock 数据 |
| 商城 | GET | `/api/bff/mall/categories` | 登录 | query `keyword?`, `page/current?`, `size/pageSize?` | `PageResult<Map<String,Object>>` | 查询小程序可见商城分类树 |
| 商城 | GET | `/api/bff/mall/products` | 登录 | query `keyword?`, `categoryId?`, `recommendationId?`, `couponId?`, `sort?`, `page/current?`, `size/pageSize?` | `PageResult<Map<String,Object>>` | 查询小程序可见商城商品；后端按后台商品 `published/onSale/miniProgram` 和前端筛选条件过滤 |
| 商城 | GET | `/api/bff/mall/products/{spuId}` | 登录 | path `spuId` | `Map<String,Object>` | 查询商城商品详情；响应包含当前 token 用户收藏状态 `favorited`；未发布、下架或未开放小程序渠道返回稳定业务错误 |
| 商城 | GET | `/api/bff/mall/recommendations` | 登录 | query `placement?`, `keyword?`, `page/current?`, `size/pageSize?` | `PageResult<Map<String,Object>>` | 查询小程序可见推荐位 |
| 商城 | GET | `/api/bff/mall/gifts/available` | 登录 | query `orderAmountCent=0`, `itemIds?`, `skuIds?`, `quantity=0`, `page/current?`, `size/pageSize?` | `PageResult<Map<String,Object>>` | 查询当前订单可用赠品规则；按金额、件数、商品范围和有效期过滤 |
| 商城评价 | GET | `/api/bff/mall/reviews` | 登录 | query `productId`, `page?`, `size?` | `MallReviewsData` | 商品详情和评价列表页读取真实商城评价；仅返回审核通过记录，响应文本、标签、头像和图片 URL 会经过 `MallRuntimeSanitizer` 净化 |
| 商城评价 | GET | `/api/bff/mall/reviews/mine` | 登录 | 无 | `MemberReviewLookupData` | 查询当前 token 用户已提交的商城评价，用于订单页判断是否还处于待评价；该接口不返回订单列表，也不承载待支付订单过滤 |
| 商城收藏 | GET | `/api/bff/mall/favorites` | 登录 | 无 | `FavoritesData` | 查询当前登录用户真实收藏列表；后端走 member-service 收藏事实链路，并结合后台商城商品实时判断 `invalid` 失效态 |
| 商城收藏 | POST | `/api/bff/mall/favorites` | 登录+签名 | `{ "productId": "...", "spuId": "..." }`，二选一 | `FavoriteMutationResult` | 收藏商城商品；后端校验商品已发布、在售且开放 `miniProgram` 渠道 |
| 商城收藏 | DELETE | `/api/bff/mall/favorites/{productId}` | 登录+签名 | path `productId` | `FavoriteMutationResult` | 取消收藏商城商品；仍只按当前 token 用户处理，不接受会员号或 openId |
| 商城购物车 | GET | `/api/bff/mall/cart` | 登录 | 无 | `CartData` | 查询当前登录用户真实购物车；BFF 使用 Redis 保存用户购物车行，并按后台商城商品重新水合价格、库存、上下架、配送和售后字段 |
| 商城购物车 | GET | `/api/bff/mall/cart/count` | 登录 | 无 | `{ "totalQuantity": 0 }` | 查询当前登录用户购物车总件数 |
| 商城购物车 | POST | `/api/bff/mall/cart/items` | 登录+签名 | `{ "productId": "...", "spuId": "...", "skuId": "...", "skuText": "...", "quantity": 1, "checked": true }` | `CartData` | 加入购物车；`productId/spuId` 二选一，后端校验商品 `published/onSale/miniProgram`、SKU 在售和库存 |
| 商城购物车 | PATCH | `/api/bff/mall/cart/items/{itemId}` | 登录+签名 | path `itemId`, body `{ "quantity": 2, "checked": true }` | `CartData` | 更新数量或勾选状态；`quantity=0` 等同移除该项 |
| 商城购物车 | DELETE | `/api/bff/mall/cart/items/{itemId}` | 登录+签名 | path `itemId` | `CartData` | 删除当前登录用户购物车项 |

`CartData.groups[].items[]` 和根字段 `items[]` 均对齐小程序 `MallCartItem`，包含 `id/productId/skuId/title/subtitle/image/price/priceCent/marketPrice/marketPriceCent/tag/salesText/quantity/checked/skuText/merchantName/promotionTags/giftText/canRefund/canAfterSale/shippingRule/stock`。`summary.totalAmount/totalAmount` 为元，`summary.totalAmountCent/totalAmountCent` 为分；前端下单仍需走 `POST /api/bff/orders/confirm` 做价格和库存二次校验。

`FavoritesData` 形状为：

```json
{
  "items": [
    {
      "id": "spu_001",
      "title": "商品标题",
      "subtitle": "商品副标题",
      "image": {
        "src": "https://...",
        "alt": "商品标题"
      },
      "price": 48.00,
      "marketPrice": 58.00,
      "tag": "新品",
      "salesText": "已售 20",
      "invalid": false,
      "favoritedAt": "2026-06-20 07:30:00"
    }
  ],
  "totalCount": 1
}
```

`FavoriteMutationResult` 形状为：

```json
{
  "favorited": true
}
```

### 优惠、订单和支付

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| 优惠 | POST | `/api/bff/promotion/quote` | 登录+签名 | `PromotionQuoteRequest` 形状 JSON，不传 `userId` | `Map<String,Object>` | 促销试算；BFF 内部注入当前 token 用户；后端会从 `items` 和 `context` 推导商品/SKU/酒店/票务目标 ID 与业务日期，校验 `selectedCouponNos` 是否适用于当前订单；响应 `availableCoupons[].selected=true` 表示该券已被本次试算选中，前端应据此把券按钮渲染为 `已选`；折扣券 `couponType=PERCENT` 会返回 `discountPercent/maxDiscountCent`，选中后按折扣率对匹配商品行试算，不再把面额 0 当成 0 元立减 |
| 优惠 | POST | `/api/bff/promotion/lock` | 登录+签名 | `{ "quoteSnapshotNo": "...", "orderNo": "..." }` | `Map<String,Object>` | 锁定优惠；promotion-service 校验快照属于当前 token 用户 |
| 优惠 | POST | `/api/bff/promotion/confirm` | 登录+签名 | `{ "promotionSnapshotNo": "...", "orderNo": "...", "payNo": "..." }` | `Map<String,Object>` | 支付成功后核销优惠；校验快照归属 |
| 优惠 | POST | `/api/bff/promotion/release` | 登录+签名 | `{ "promotionSnapshotNo": "...", "orderNo": "...", "reason": "..." }` | `Map<String,Object>` | 取消或超时释放优惠；校验快照归属 |
| 优惠 | GET | `/api/bff/promotion/coupons/available` | 登录 | query `sceneType`, `orderAmountCent=0`, `itemIds?`, `skuIds?`, `visitDate?`, `checkInDate?`, `checkOutDate?` | `Map<String,Object>` | 查询当前 token 用户可用券；BFF 转发商品/SKU/业务日期给 promotion，响应不返回 `userId`；该接口不接收 `selectedCouponNos`，前端不能用它清空本地已选状态；酒店场景会按 `[checkInDate, checkOutDate)` 整段入住区间判断节假日黑名单和节假日券可用性，不再只看 `checkInDate`；后台多业态券模板若配置多个 `applicableBusinessTypes/applicableSceneTypes`，保存后会同步成 promotion `sceneType=ALL`，不再静默收窄成首项场景；折扣券补齐 `discountPercent/maxDiscountCent`，`discountAmountCent` 仍为模板面额（折扣券通常为 0），前端用折扣率展示 5 折而不是当成 0 元券过滤 |
| 优惠 | POST | `/api/bff/promotion/coupons/claim` | 登录+签名 | `{ "templateNo": "...", "idempotentKey?" : "..." }` 或 `{ "activityId": "..." }` | `PromotionCouponClaimResponse` 或 `{ activityId, activityName, couponNos[], coupons[], successCount, failCount }` | 当前 token 用户领取 promotion 券模板；传 `idempotentKey` 时同一用户、同一券模板、同一活动身份重复提交会返回首次领券响应，不重复发券；传 `activityId` 且不传 `templateNo` 时，BFF 会读取后台已发布且 `claimMethod=manualClaim` 的领券活动，展开普通券 `giftItems[]` 后逐张发券并返回本次 `couponNos[]`，模板号优先使用子项 `templateNo -> couponTemplateId -> templateId`，`giftObjectId` 保持发券批次 ID 并随 `issueBatchId/batchId/giftId/couponTemplateId` 一起透传；活动券来源写为 `source=claimActivity/sourceName=activityName`，并同步镜像到后台 `coupon-instances` 同源券实例事实链；若活动 `claimMethod!=manualClaim`，返回稳定业务错误 `PROMOTION_CLAIM_ACTIVITY_METHOD_UNSUPPORTED`；下游业务错误会透传稳定 `code/message` |
| 活动中心 | GET | `/api/bff/activity-center/free-claim-activities` | 登录 | query `placement?=couponCenter`, `displayTab?=recommend`, `page?`, `pageSize?` | `PageResult<Map<String,Object>>` | 小程序免费领券活动卡列表；BFF 只从登录态注入当前用户身份，响应按活动维度返回 `activityId/activityName/bannerImage/shareTitle/startAt/endAt/activityStatus/claimLimitPerMember/dailyLimit/claimedByCurrentMember/canClaim/cannotClaimReason/canClaimAll/claimableGiftCount/totalCouponCount/giftItems[]`，不会把多个活动下的券打平成一个列表；普通券 `giftItems[].giftObjectId` 保持发券批次 ID 语义，promotion 运行态按 `issueBatchId -> batchId -> giftObjectId` 解析发券批次后回填真实模板，`giftItems[]` 每项补齐 `giftId/issueBatchId/batchId/templateNo/couponTemplateId/displayName/claimUnitCount=1/claimedByCurrentMember/remainingStock/canClaim/cannotClaimReason`，其中 `claimedByCurrentMember` 按当前登录会员、活动、券模板对应的 CRM 券实例事实计算，历史已领子券返回 `canClaim=false/cannotClaimReason=当前会员已领取`；已领子项同时返回 `couponNo/couponNos[]/couponInstances[]`，券实例摘要含 `couponNo/couponTemplateId/templateNo/batchId/issueBatchId/couponStatus/status/claimAt/expiredAt/giftId`，未领子项不返回其它会员券号 |
| 活动中心 | GET | `/api/bff/activity-center/free-claim-activities/{activityId}` | 登录 | path `activityId` | `Map<String,Object>` | 查询指定免费领券活动详情和当前会员领取状态；活动不可领时返回 `canClaim=false/cannotClaimReason`，礼品仍按该活动自己的 `giftItems[]` 返回，并逐项返回 gift 级 `claimedByCurrentMember/canClaim/cannotClaimReason`，历史已领子券不会继续展示为可领；已领子项返回当前登录会员自己的 `couponNo/couponNos[]/couponInstances[]`，用于跳转券详情 |
| 活动中心 | POST | `/api/bff/activity-center/free-claim-activities/{activityId}/claim` | 登录+签名 | `{ "claimMode": "activityAll\|singleGift", "giftId?", "quantity?": 1, "idempotentKey": "..." }`；兼容：不传 `claimMode` 但传 `giftId` 视为 `singleGift`，两者都不传视为 `activityAll` | `{ claimRecordId, activityId, activityName, claimMode, claimedGiftId?, claimedGiftItems[], failedGiftItems[], issuedCount, couponNos[], couponInstances[], claimedByCurrentMember, canClaim, canClaimAll, nextAction? }` | 活动级领取只领取当前可领的 gift；单券直领只领取指定 `giftId`；BFF 调底层领券时优先使用子项 `templateNo -> couponTemplateId -> templateId` 作为券模板号，`giftObjectId` 保持批次 ID 并随 `issueBatchId/batchId/giftId/couponTemplateId` 一起透传；P0 每个 gift 固定发 1 张券，`quantity>1` 不会按数量多发，`sendNumber` 仅展示；`idempotentKey` 必填，BFF 按 `idempotentKey + giftId/templateNo` 派生单券幂等键；`claimedGiftItems[]` 返回 `giftId/giftObjectId/couponTemplateId/issuedCount/couponInstances[]`，`failedGiftItems[]` 返回 `giftId/giftObjectId/couponTemplateId/issuedCount=0/errorCode/errorMessage` 并保留 `code/message` 兼容；当前用户身份只来自登录态，前端传 `memberNo/openId/externalUserId/phone/userId` 会被忽略 |
| 活动中心 | GET | `/api/bff/activity-center/free-claim-activities/{activityId}/my-records` | 登录 | query `page?`, `pageSize?` | `PageResult<Map<String,Object>>` | 查询当前 token 会员在该活动下的领取记录，记录来自同源 CRM 券实例，按活动和当前会员过滤 |
| 优惠 | POST | `/api/bff/promotion/coupons/exchange` | 登录+签名 | `{ "exchangeCode": "..." }` | `PromotionCouponClaimResponse` | 当前 token 用户按真实兑换码兑换；兑换码不存在、已用或过期返回稳定业务错误；下游 promotion 业务错误不再统一包装成 BFF `INTERNAL_ERROR`；管理端 `/api/admin-config/marketing/coupon-codes/generate|import` 返回的 `exchangeCode` 是小程序兑换码，新生成自有码为 8 位短码；提交时大小写、空格和连字符会归一化 |
| 优惠 | POST | `/api/bff/promotion/coupons/refund-return` | 登录+签名 | `{ "orderNo": "...", "refundNo": "...", "couponNos": ["..."], "refundAmountCent": 100, "refundType": "PARTIAL", "idempotencyKey": "...", "reason": "..." }` | `PromotionCouponRefundReturnResponse` | 退款成功后按当前 token 用户、订单号和可选 `couponNos` 精确退回已核销券；传 `idempotencyKey` 时同一用户重复提交会复用首次退券响应；响应新增 `pendingReviewCount/pendingReviewCouponNos/notReturnedCount/notReturnedCouponNos`，用于区分已返还、人工审核返还、核销后不返还三类结果 |
| K 币 | GET | `/api/bff/member/kcoin/balance` | 登录 | 无 | `Map<String,Object>` | 查询当前 token 用户 K 币余额；商城、酒店、门票订单支付不新增 K 币，历史订单退款成功后余额会按该订单曾入账 points 的扣减结果返回；响应不返回 `memberNo/memberId/openId/externalUserId/phone` |
| K 币 | GET | `/api/bff/member/kcoin/ledgers` | 登录 | query `page?`, `pageSize?`, `bizType?` | `PageResult<Map<String,Object>>` | 查询当前 token 用户 K 币流水；新订单支付不产生 K 币增加流水，历史订单退款若扣减曾入账 points，会出现 `changeType=decrease` 的负数扣减流水 |
| K 币 | POST | `/api/bff/member/kcoin/exchanges` | 登录+签名 | `{ "itemNo": "...", "quantity": 1, "idempotencyKey": "..." }` | `Map<String,Object>` | K 币兑换成功后扣减余额并返回 `couponNos`；同一 `couponNo` 同步进入 `/api/bff/member/coupons`；下游 member-service 业务错误会透传稳定 `code/message`，不再统一包装成 BFF `INTERNAL_ERROR`；2026-06-19 起该接口只锁定 `itemType=EXCHANGE` 的兑换商品，`COUPON` 域入口不再被误当成 K 币兑换商品消费 |
| 订单 | POST | `/api/bff/orders/confirm` | 登录+签名 | `OrderUnifiedRequest` | `OrderConfirmResponse` | 统一确认单；酒店、商城、票务基于后台库存/价格重新试算，并通过 promotion quote 按商品/SKU/日期目标规则校验已选券 |
| 订单 | POST | `/api/bff/orders` | 登录+签名 | `OrderUnifiedRequest` | `BffOrderCreateResponse` | 统一创建订单；订单号按业务前缀 `TKT/MAL/HTL` 区分；门票订单创建后保持待支付，前端需继续调用 `/pay` |
| 订单 | POST | `/api/bff/orders/{orderNo}/pay` | 登录+签名 | `OrderPaymentRequest?` | `BffOrderPaymentResponse` | 为已创建订单发起预支付；门票、商城、酒店均走 pay-service；支持显式传当前运行小程序 `appId`，BFF 会保留原始大小写透传给 pay-service，避免微信 JSAPI 预下单串到错误主体；订单非 `PENDING_PAYMENT/PAYING` 时返回 `ORDER_PAYMENT_NOT_ALLOWED` |
| 订单 | POST | `/api/bff/orders/{orderNo}/cancel` | 登录+签名 | `OrderCancelRequest?` | `OrderOperationResponse` | 取消未支付订单，释放库存锁和优惠券锁 |
| 订单 | POST | `/api/bff/orders/{orderNo}/refunds` | 登录+签名 | `OrderRefundRequest?` | `OrderOperationResponse` | 发起订单退款；智游宝票务先查订单详情，`alreadyCheckNum/usedNum>0` 返回 `ORDER_ZHIYOUBAO_ALREADY_VERIFIED` 且不发起支付退款，查询失败返回 `ORDER_ZHIYOUBAO_STATUS_QUERY_FAILED`；未核销时同步智游宝退票，退款号优先使用本地子票号或智游宝回传的 `scenicThirdCode/subOrderCode`，最后才兜底父订单号；后台 `ADMIN` 审核退款仍不受智游宝结果阻断 |
| 订单 | POST | `/api/bff/orders/{orderNo}/confirm-receive` | 登录 | `OrderConfirmReceiveRequest?` | `OrderConfirmReceiveResponse` | 商城订单会员确认收货；该 `POST` 走登录态免签名白名单，成功后推进到 `COMPLETED/FULFILLED/PENDING_REVIEW` |
| 订单 | POST | `/api/bff/orders/submit` | 登录+签名 | `OrderSubmitRequest` | `BffOrderSubmitResponse` | 旧兼容下单入口；票务场景会转入统一创建链路，按 `attributes.visitDate` 或 `context.visitDate` 做后台库存、价格、每日售卖窗口和履约配置校验；每日售卖窗口只在 `visitDate=服务端当天` 时阻断，未来游玩日不因当前时间段被拦截；新酒店、商城、票务订单建议使用统一订单接口 |
| 订单 | GET | `/api/bff/orders` | 登录 | query `sceneType=TICKET/MALL/HOTEL/ALL`, `startAt?`, `endAt?` | `List<BffOrderView>` | 我的订单列表；响应不返回 `userId`；`sceneType=ALL` 聚合票务、商城、酒店三业态并按创建时间倒序；`startAt/endAt` 格式 `yyyy-MM-dd HH:mm`，不传默认最近 1 年，只传一端自动补齐 1 年，最大跨度 1 年，超出返回 `ORDER_TIME_RANGE_TOO_LARGE`；`items[].attributes` 会带 `imageUrl/imageSrc/mainImageUrl`；`PENDING_PAYMENT/PAYING` 且创建超过 30 分钟的未支付订单不再返回；订单项快照为 `doubleDay` 时不返回对应 `ticketVouchers[]`；套餐主单 `packageItems[]` 含 `gift/giftText/giftLabel/unitSettlePriceCent`，赠品不可退 |
| 订单 | GET | `/api/bff/orders/page` | 登录 | query `sceneType?=ALL`, `status?=all/pendingPay/pendingReceive/pendingReview/aftersale/订单状态`, `startAt?`, `endAt?`, `page/current?`, `size/pageSize?` | `BffOrderPageResponse` | 订单中心全量分页清单；响应包含 `list/items/total/page/current/size/pageSize/statusCounts/tabCounts/sceneCounts/tabs`，其中 `tabs[]` 返回 `key/text/count`；默认查询当前 token 用户最近 1 年订单，最大时间跨度 1 年；`items[].attributes` 会带商品图；`status=aftersale` 覆盖退款中、部分退款、已退款、售后中、已取消、已关闭订单；订单项快照为 `doubleDay` 时不返回对应 `ticketVouchers[]`，混合订单保留其他票 |
| 订单 | GET | `/api/bff/orders/status-counts` | 登录 | query `sceneType?=ALL`, `startAt?`, `endAt?` | `BffOrderStatusCountsResponse` | 订单中心轻量状态计数；响应包含 `total/statusCounts/tabCounts/sceneCounts/tabs`；计数由 order-service 按当前用户范围、会员范围、1 年时间窗和超时未支付过滤口径直接聚合，`tabCounts.aftersale` 与 `/page?status=aftersale` 同口径包含已取消/已关闭订单 |
| 订单 | GET | `/api/bff/orders/{orderNo}`、`/api/bff/orders/{orderNo}/detail` | 登录 | path `orderNo` | `BffOrderView` | 订单详情；待使用/部分核销的智游宝票务订单会先主动查询智游宝详情，已核销则更新本地订单、履约和票实例后返回最新 `USED/FULFILLED`；主动查询即使看到 `returnNum` 增加也只同步状态，不会据此自动微信退款，支付退款仅由智游宝真实退票推送回调触发；同步失败时仍返回原本地结果；`/detail` 为前端兼容别名；订单项快照为 `doubleDay` 时不返回对应 `ticketVouchers[]`，也不补查二维码；快速通自产码和年卡仍走各自本地资产链路。跨业态套餐 `productType=package` 详情读顶层 `packageItems[]`（与 `packageDetail.items[]` 同一批）：每项是伪子单，带二维码、状态、`trackText` 和商品快照，不是独立 `park_order`；子项回传 `gift/giftText/giftLabel/unitOriginalPriceCent/unitSettlePriceCent`，赠品 `canRefund=false`、`canRefundText=赠送项目不退款`；`items[]` 仍只有主套餐一行 |
| 订单 | GET | `/api/bff/orders/{orderNo}/package-items/{itemNo}` | 登录 | path `orderNo`、`itemNo` | 套餐伪子单详情 Map | 订单明细点击套餐子项商品；返回该伪子单的二维码、状态、`product` 快照，以及 `gift/giftText/giftLabel/unitSettlePriceCent/canRefund`；也可按 `itemNo` 或 `subOrderNo` 查询。找不到返回 `ORDER_PACKAGE_ITEM_NOT_FOUND`。登录 GET 不签名 |
| 订单 | GET | `/api/bff/orders/{orderNo}/status-snapshot` | 登录 | path `orderNo` | `OrderStatusSnapshotView` | 订单详情页轻量轮询快照；待使用/部分核销的智游宝票务订单先主动查询详情并同步核销状态，已核销返回 `USED/FULFILLED` 和最新 `ticketVouchersSummary.usedNum`；主动查询看到退票数量变化时不同步为已支付退款；双日票摘要继续保留空 `ticketCode/voucherCode` 的状态与使用次数，该结构本身不含二维码图片；智游宝临时不可用时保留原本地快照；同时返回支付、履约、售后、物流、评价状态和 `version` |
| 订单售后 | GET | `/api/bff/orders/{orderNo}/aftersales/types` | 登录 | path `orderNo` | `AftersaleTypeData` | 返回商城订单售后类型页需要的结构化数据 |
| 订单售后 | GET | `/api/bff/orders/{orderNo}/aftersales/draft` | 登录 | path `orderNo`, query `typeText?` | `AftersaleDraftData` | 返回商城订单售后申请页草稿数据 |
| 订单售后 | POST | `/api/bff/orders/{orderNo}/aftersales` | 登录+签名 | `AftersaleSubmitRequest` | `OrderOperationResponse` | 提交商城订单售后申请；BFF 收口申请原因、备注和退款调用；下游退款失败会返回稳定业务错误 `BFF_ORDER_AFTERSALE_SUBMIT_FAILED`，不再冒 `INTERNAL_ERROR` |
| 订单售后 | GET | `/api/bff/orders/aftersales` | 登录 | 无 | `AftersaleListData` | 返回当前会员订单中心退款/售后同口径记录列表；`records[]` 覆盖三业态 `REFUND_REQUESTED/REFUNDING/PART_REFUNDED/REFUNDED/AFTER_SALE/CANCELED/CANCELLED/CLOSED`，不再只返回商城 `REFUNDING/REFUNDED`；`tabs[]` 仍为 `all/processing/refund` |
| 订单售后 | GET | `/api/bff/orders/{orderNo}/aftersales/progress` | 登录 | path `orderNo`, query `typeText?`, `reasonText?` | `AftersaleProgressData` | 返回售后列表记录的进度页结构化数据；申请/提交售后仍仅支持商城订单，但进度展示支持售后列表返回的票务、商城、酒店退款/取消/关闭终态订单；当订单已存在智游宝/深大等三方失败文案时，`reasonText` 和进度首步文案会优先显示真实失败原因，不再回落成“用户在小程序提交退款申请”；若订单上下文暂未补齐，BFF 还会继续回退读取 `ticketVouchers[].rawFields.description/message/error/detail` |
| 订单物流 | GET | `/api/bff/orders/{orderNo}/logistics` | 登录 | path `orderNo` | `LogisticsData` | 返回商城订单物流详情页所需的结构化数据 |
| 订单评价 | GET | `/api/bff/orders/reviews/draft` | 登录 | query `orderNo`, `itemId?` | `ReviewDraftData` | 返回商城订单评价草稿，只包含当前 token 用户可评价的真实订单商品 |
| 订单评价 | POST | `/api/bff/orders/reviews` | 登录+签名 | `CreateOrderReviewRequest` | `CreateOrderReviewResponse` | 提交商城订单评价，写入后台审核表并进入待审核状态 |
| 支付 | POST | `/api/bff/pay/prepay` | 登录+签名 | JSON Map，不传 `userUuid/channelOpenId/payerId` | `Map<String,Object>` | 创建预支付单；BFF 内部注入渠道用户标识；新订单链路优先使用 `/api/bff/orders/{orderNo}/pay` |
| 支付 | GET | `/api/bff/pay/payments/{payNo}` | 登录 | path `payNo` | `Map<String,Object>` | 主动查询支付状态；pay-service 校验支付流水属于当前 token 用户 |

### 调度触发

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| 调度 | POST | `/api/bff/xxl-job/holiday/sync` | 登录+签名 | query `years?` | `Map<String,Object>` | 手动同步节假日并刷新 Redis，通常不是小程序普通用户入口 |

## 主要请求字段

### `MiniProgramLoginRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `platform` | 是 | 小程序渠道，`WECHAT` 或 `ALIPAY` |
| `code` | 是 | 微信 code 或支付宝 authCode |
| `appId` | 否 | 多小程序场景使用 |

### `AuthTokenResponse`

| 字段 | 说明 |
| --- | --- |
| `tokenType` | 固定 `Bearer` |
| `accessToken` | 短期访问令牌 |
| `expiresIn` | accessToken 剩余秒数 |
| `refreshToken` | 刷新令牌 |
| `refreshExpiresIn` | refreshToken 剩余秒数 |
| `signSecret` | 当前会话签名密钥，前端只在 HTTPS 环境保存使用 |

### `LogoutRequest`

前端会员登出按钮调用 `POST /api/bff/auth/logout`。这个接口没有单独的会员账号概念，实际作用是让当前小程序/BFF 登录态失效；因为会员状态由 token 内部关联，所以 token 失效后前端也应清空本地会员态。

请求体可以不传；如果前端本地还持有 refreshToken，建议一起传入，让 refreshToken 同步失效：

```json
{
  "refreshToken": "xxx"
}
```

成功响应：

```json
{
  "success": true,
  "code": "OK",
  "message": "success",
  "data": null
}
```

前端处理：

- 调用成功后清空本地 `accessToken`、`refreshToken`、`signSecret` 和会员状态缓存。
- 再进入会员页时，重新走 `POST /api/bff/auth/mini-program/login` 和 `GET /api/bff/auth/member/status`。

### `MiniProgramPhoneAuthorizeRequest`

调用前必须先完成 `POST /api/bff/auth/mini-program/login` 获取小程序/BFF 登录态。本接口使用当前 token 对应的服务端登录态绑定会员资料，不接受前端明文手机号，也不接受前端传 openId/userId/memberNo。

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `code` | 微信必填 | 微信 `getPhoneNumber` 返回的手机号动态 code；code 一次性且有效期短，前端拿到后立即调用后端 |
| `response` | 支付宝必填 | 支付宝 `my.getPhoneNumber` 返回的 `res.response`；可以是完整报文 JSON，也可以是拆出的 `response` 密文 |
| `encryptedData` | 否 | 支付宝密文兼容字段；与 `response` 二选一，优先使用 `response` |
| `sign` | 否 | 支付宝返回签名；如 `res.response` 是完整报文 JSON 可不单独传，UAT/生产配置 `ALIPAY_PUBLIC_KEY` 后后端会验签 |
| `signType` | 否 | 支付宝签名类型，不传默认 `RSA2` |

前端调用方式：

- 微信：用户点击授权手机号按钮后，将事件里的 `code` 提交到本接口。
- 支付宝：调用 `my.getPhoneNumber` 后，将 `res.response` 原样提交到本接口；如果前端已拆出 `response/sign/signType`，也可以分别透传。
- 本接口是 `POST` 写接口，需要 `Authorization: Bearer <accessToken>` 和 BFF 签名头。
- 调用手机号授权前，建议先调用 `GET /api/bff/auth/member/status`；如果返回了 `memberInfo.phone`，前端不要再次拉起手机号授权。

微信错误码补充：

| 错误码 | 场景 | 前端处理 |
| --- | --- | --- |
| `MINI_PROGRAM_WECHAT_PHONE_CODE_REQUIRED` | 未提交微信 `getPhoneNumber` 返回的动态 `code` | 重新拉起手机号授权并提交新的 `event.detail.code` |
| `MINI_PROGRAM_WECHAT_TOKEN_HTTP_ERROR` | BFF 请求微信 `stable_token` 发生 HTTP 错误 | 展示授权失败并允许重试；不要求前端改请求头 |
| `MINI_PROGRAM_WECHAT_PHONE_HTTP_ERROR` | BFF 请求微信手机号接口发生 HTTP 错误 | 展示授权失败并允许重试；确认 `code` 来自手机号授权事件而不是 `wx.login` |
| `MINI_PROGRAM_WECHAT_TOKEN_FAILED` | 微信 `stable_token` 返回业务错误码 | 展示授权失败并允许重试 |
| `MINI_PROGRAM_WECHAT_PHONE_FAILED` | 微信手机号接口返回业务错误码 | 重新拉起手机号授权并提交新的动态 `code` |
| `MINI_PROGRAM_WECHAT_PHONE_MISSING` | 微信响应成功但未返回手机号 | 提示用户重新授权或联系客服 |

### `MiniProgramMemberStatusResponse`

用 `Authorization: Bearer <accessToken>` 调用。服务端会用 token 内部关联的小程序身份查询会员资料，不接受前端传 openId、memberNo 或 memberId。

```json
{
  "memberLoggedIn": true,
  "memberInfo": {
    "nickName": "Hello Kitty",
    "avatarUrl": "https://...",
    "phone": "13800000000",
    "birthday": "1990-01-01",
    "gender": "FEMALE",
    "levelCode": "L1",
    "levelName": "初级会员",
    "levelNo": 1,
    "badgeColor": "#FFC23D",
    "iconUrl": "https://...",
    "growthValue": 0,
    "status": "ENABLED"
  },
  "newUserGift": {
    "activityId": "newgift_xxx",
    "activityName": "新人注册礼",
    "recordId": "newgift_record_xxx",
    "popupTitle": "欢迎来到乐园",
    "popupSubtitle": "已为你准备 3 张新人礼券",
    "popupButtonText": "立即查看",
    "popupImageUrl": "https://...",
    "couponNos": ["CPN001", "CPN002", "CPN003"],
    "giftItems": [],
    "popupStatus": "pending"
  }
}
```

| 字段 | 说明 |
| --- | --- |
| `memberLoggedIn` | `true` 表示当前 token 已查询到带手机号的会员资料 |
| `memberInfo` | 会员基础信息；未成为会员或未授权手机号时为 `null` |
| `memberInfo.phone` | 当前会员手机号 |
| `newUserGift` | 当前待展示新人礼；没有命中时为 `null` |

前端判断规则：

- `memberInfo == null`：当前小程序登录态还没有关联带手机号的会员资料，前端可拉起微信/支付宝手机号授权。
- `memberInfo != null`：当前小程序登录态已关联会员资料，不要再次拉起手机号授权。
- `newUserGift != null`：当前会员有待展示新人礼弹窗；前端展示后先回 `shown`，用户确认或关闭后再回 `confirmed/closed`。
- 响应不包含 `memberNo`、`memberId`、`openId`、`externalUserId`、支付宝 `userId`。

### `MiniProgramPhoneAuthorizeResponse`

| 字段 | 说明 |
| --- | --- |
| `platform` | 当前登录渠道，`WECHAT` 或 `ALIPAY` |
| `phoneNumber` | 官方返回手机号，境外手机号可能带区号 |
| `purePhoneNumber` | 不带区号手机号；会员资料 `phone` 优先写该字段 |
| `countryCode` | 国家或地区码，默认 `86` |
| `profile` | 绑定手机号后的 `CrmMemberProfileView` |
| `isRegister` | 当前授权后是否已成为带手机号会员 |
| `registeredNow` | 是否本次授权刚完成注册/绑手机号 |
| `newUserGift` | 本次授权后可直接展示的新人礼；没有命中时为 `null` |

### `MiniProgramNewUserGiftView`

| 字段 | 说明 |
| --- | --- |
| `activityId` | 新人礼活动 ID |
| `activityName` | 新人礼活动名称 |
| `recordId` | 当前会员这次触发记录 ID |
| `popupTitle` / `popupSubtitle` / `popupButtonText` / `popupImageUrl` | 弹窗展示文案和图片 |
| `couponNos` | 本次实际发到会员名下的券号列表，顺序和 `giftItems[]` 对齐 |
| `giftItems[]` | 按新人礼配置项数返回展示礼品；每项返回 `couponTemplateId/couponName/displayName/templateName/imageUrl/amountText/thresholdText/validityText/couponNo`，其中 `couponName/displayName/templateName` 优先来自真实券模板，不再使用运营礼品名 `giftObjectName`；`couponType=GIFT` 或 0 元模板的 `amountText` 返回 `专享` |
| `popupStatus` | `pending` 或 `shown` |

### `BffImageUploadResponse`

`POST /api/bff/files/images` 使用 `multipart/form-data`：

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `file` | 是 | 图片文件，支持 JPEG、PNG、GIF、WebP，最大 10MB |

响应：

```json
{
  "imageUrl": "https://hellokitty-uat.yoursite.xin/ng/2026/06/08/xxxx.jpg"
}
```

错误码：

| 错误码 | 场景 |
| --- | --- |
| `AUTH_TOKEN_MISSING` | 未带登录 token |
| `BFF_FILE_EMPTY` | 未上传 `file` 或文件为空 |
| `BFF_FILE_TOO_LARGE` | 图片超过 10MB |
| `BFF_FILE_TYPE_NOT_ALLOWED` | 非 JPEG、PNG、GIF、WebP 图片内容 |
| `BFF_FILE_STORAGE_ERROR` | 图片保存失败 |

### `CrmMemberProfileUpdateRequest`

字段：`nickName`、`avatarUrl`、`phone`、`idCardNo`、`birthday`、`gender`、`regionCode`、`regionName`、`carPlateNo`、`onlineStoreUrl`。

### `CrmMemberAddressUpdateRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `addressNo` | 否 | 为空时新增，传值时编辑 |
| `contactName` | 是 | 收货人 |
| `phone` | 是 | 手机号 |
| `provinceCode` / `provinceName` | 否 | 省份 |
| `cityCode` / `cityName` | 否 | 城市 |
| `districtCode` / `districtName` | 否 | 区县 |
| `detailAddress` | 是 | 详细地址 |
| `defaultAddress` | 是 | 是否默认地址 |

### `OrderUnifiedRequest`

用于 `POST /api/bff/orders/confirm` 和 `POST /api/bff/orders`。前端只提交用户选择项，不提交商品名、价格或库存；服务端会按 admin-config 后台票务、商城 SKU、酒店房态重新取价和锁库存。

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `sceneType` | 是 | `OrderSceneType` 枚举字符串：`TICKET` 票务、`MALL` 商城、`HOTEL` 酒店 |
| `memberLevel` | 否 | 会员等级 |
| `channel` | 否 | 不传默认小程序渠道 |
| `paymentChannel` | 否 | 不传默认 `WECHAT` |
| `items` | 是 | `OrderSelectionItem[]` |
| `freightAmountCent` | 是 | 运费，单位分；非商城通常传 `0` |
| `selectedCouponNos` | 否 | 用户选择的优惠券编号；`HOTEL` 场景可参与优惠券；为空数组或不传表示本次确认/下单不自动带券；前端点击选券后必须同步更新该集合，当前券号在集合内时按钮展示 `已选` |
| `context` | 否 | 订单级上下文，例如 `visitDate`、`checkInDate`、`checkOutDate` |
| `contactName` | 否 | 联系人 |
| `contactPhone` | 否 | 联系电话 |
| `remark` | 否 | 备注 |

`OrderSelectionItem` 字段：

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `lineNo` | 是 | 前端明细行号 |
| `itemId` | 是 | 票务 `productCode`、商城 `spuId/productCode`、酒店 `hotelId` |
| `skuId` | 否 | 票务 `skuId`、商城 `skuId`、酒店 `ratePlanId` |
| `itemType` | 否 | 可传 `TICKET/SKU/HOTEL_ROOM`，服务端会按 `sceneType` 归一 |
| `quantity` | 是 | 购买数量；酒店表示房间数 |
| `attributes` | 否 | 票务需 `visitDate`；酒店需 `roomTypeId/checkInDate/checkOutDate`，`ratePlanId` 可放在 `skuId` 或 attributes |

统一订单支付和售后：

- `TICKET/MALL/HOTEL` 创建订单后都只返回订单和优惠锁，不自动支付；前端随后调用 `POST /api/bff/orders/{orderNo}/pay`。
- `TICKET` 门票支付恢复真实微信支付链路：支付成功消息到达 order-service 后，后端才确认库存和优惠锁，并调用智游宝出票；出票成功后订单进入 `WAIT_USE`。普通智游宝票在订单详情的 `ticketVouchers` 返回真实凭证；订单项快照 `productType=doubleDay`，或 `productType=combo`（含 `sameDay/doubleDay`）的套票，仍正常出票并发送短信，但不返回对应 `ticketVouchers[]` 元素。套餐 `productType=combo` 的订单详情会按快照 `packageComposition` 把 `items[]` 拆成多条展示项（标题追加 `-成人`/`-儿童` 等），`ticketVouchers[]` 仍为空。combo 套餐智游宝出票 `quantity` 等于购买份数，不再按 `packagePersonCount` 放大。跨业态套餐 `productType=package` 与 combo 套票完全独立：支付成功后不拆真实子单，按 `packageItems[]` 写入伪子单（`park_package_fulfillment`，`subOrderNo={主单号}#{itemNo}`）；门票子项走智游宝出主二维码，餐饮/旅拍/商品券发会员券供 POS 核销，速享/见面会/剧场扫主码核销。订单详情读顶层 `packageItems[]`（与 `packageDetail.items[]`/`packageDetail.packageItems[]` 同一批）每项带二维码、状态、`trackText` 和商品快照；点击商品调用 `GET /api/bff/orders/{orderNo}/package-items/{itemNo}`，券可走 `GET /api/bff/member/coupons/{couponNo}`，票可走 `GET /api/bff/tickets/products/{productCode}`。小程序列表只返回套餐主单。套餐下单需提前 1 天、出行人 2 大 1 小；失败错误码 `ORDER_PACKAGE_ADVANCE_PURCHASE_REQUIRED` / `ORDER_PACKAGE_ITEM_SOLD_OUT` / `ORDER_PACKAGE_TRAVELER_INVALID` / `ORDER_PACKAGE_SALE_ENDED`。已有子项核销后线上退款返回 `ORDER_PACKAGE_PARTIAL_USED_REFUND_FORBIDDEN`。
- 统一订单场景枚举定义在后端 common 模块 `com.example.hellokitty.common.order.OrderSceneType`，前端请求 JSON 直接传枚举名字符串。
- 订单号前缀：票务 `TKT`、商城 `MAL`、酒店 `HTL`。
- 统一订单支付会由 BFF 把订单 `sceneType` 传给 pay-service，pay-service 按场景选择微信支付商户；门票支付使用门票场景微信商户配置。已支付、已出票或已完成等非待支付状态再次调用 `/pay` 时返回 `ORDER_PAYMENT_NOT_ALLOWED`。
- 票务确认单和创建单：`visitDate` 早于服务端今天（Asia/Shanghai）返回 `ORDER_VISIT_DATE_PASSED`（游玩日期不能早于今天，请重新选择游玩日期）；只在 `visitDate` 等于服务端当天时按后台票务商品 `dailySaleStartTime/dailySaleEndTime` 校验当前时间；不在每日售卖时间内返回 `ORDER_TICKET_DAILY_SALE_TIME_CLOSED`，配置格式或起止顺序异常返回 `ORDER_TICKET_DAILY_SALE_TIME_INVALID`；未来游玩日不因当前时间段被拦截。
- `POST /api/bff/orders/{orderNo}/pay` 支持前端显式传 `appId`；BFF 会优先透传请求里的 `appId` 给 pay-service，未传时回退当前登录态里的 `appId`。请求里的 `appId` 会保留原始大小写，不再做 `toUpperCase()` 归一。多小程序运行时必须传当前真实 `appId`，不要再只依赖历史登录态缓存。
- 票务订单支付成功后按订单行 `fulfillmentType` 拆分履约：普通门票 `TICKET_VOUCHER` 调智游宝出票；快速通和明星见面会 `LOCAL_FAST_PASS_VOUCHER` 生成本地票码；年卡 `ANNUAL_CARD_ASSET` 创建会员年卡资产并进入 `PENDING_ACTIVATION`。混合订单不能再按整单判断“非全本地票码就全走智游宝”。智游宝出票使用后台票务 SKU 配置的 `zhiyoubaoGoodsCode` 作为智游宝 `<goodsCode>`；仅普通门票要求配置，未配置时创建订单返回 `ORDER_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING`，不生成失败订单。智游宝业务拒绝时，已支付订单进入失败退款/补偿链路，不返回可用票码。
- 普通智游宝门票的二维码图片只取智游宝 `img`，映射到 `codeImage/qrImage`；为避免前端从文本票码自行造码，智游宝项的 `ticketCode/voucherCode/qrCodePayload/qrCodeUrl` 均为空。购买数量大于 1 时，后端会按每张票生成一条智游宝子订单和一条 `ticketVouchers[]`。订单项下单快照 `attributes.productType=doubleDay`，或 `attributes.productType=combo` 且 `attributes.dayMode=doubleDay` 时，后端在二维码补查前移除该行对应的全部 `ticketVouchers[]` 元素，混合订单保留其他非双日票凭证；判断不回查商品标题、商品编码或当前商品主数据。普通票缺图片时后端调用智游宝二维码查询并回填本地履约 payload；智游宝仍无二维码时返回 `ORDER_TICKET_CODE_IMAGE_UNAVAILABLE`，后端不本地自造二维码。年卡 `ANNUAL_CARD_ASSET` 以及快速通、明星见面会使用的 `LOCAL_FAST_PASS_VOUCHER` 不做该二维码图片校验。
- 票务单商品及批量日历的库存合并真实订单占用：已售含 `CONFIRMED` 数量、锁定含 `LOCKED` 数量，可售扣除两者和安全线并以 0 为下限；按库存编号匹配游玩日期及 SKU，取消释放与退款不计入动态占用。商品列表可售判断与下单目录使用同一口径，前端沿用已有库存字段。
- 智游宝短链普通单码页直接引用二维码图片时，后端兼容单码图片解析并保留多码流程，订单详情仍读取 `ticketVouchers[].codeImage`；页面未提供的子票编号和核销状态沿用本地履约信息，不从展示页链接生成票码。供应商响应 MIME 与实际图片格式不一致时按图片字节校验，HTTP/HTML 错误响应不作为码图。
- 智游宝票务订单退款时，小程序用户链路先查询订单详情：已核销返回 `ORDER_ZHIYOUBAO_ALREADY_VERIFIED`，查询失败返回 `ORDER_ZHIYOUBAO_STATUS_QUERY_FAILED`，两者都不会发起支付退款；管理后台 `ADMIN` 审核仍把智游宝失败转为待补偿并继续支付退款。未核销时，实际退票号优先使用 `scenicThirdCode/subOrderCode/ticketCode/voucherCode` 或本地履约票码，最后才兜底父订单号；`returnNum` 使用各票剩余可退次数 `totalNum - usedNum`。批量退票交易返回 `1015/其他错误` 时，后端自动降级为逐张单笔退票。
- 智游宝订单状态回调是票务使用状态来源：`usedNum=0` 映射 `WAIT_USE`，`0<usedNum<totalNum` 映射 `PART_USED`，`usedNum>=totalNum` 映射订单 `USED`/履约 `FULFILLED`，退票/取消回调映射 `REFUNDED/CANCELED`。
- 商城、酒店及其他涉及支付的订单支付成功后仍按现有逻辑上报深大订单；商城首单深大上报失败时，后端记录深大补偿并自动退单退款，订单详情 `context.orderFailureReason/context.fulfillmentFailureReason` 会透出可读失败原因；商城深大单据 `goodsInfo[].goodscode` 会去除 `H5MALL_CODE_` / `H5MALL_PRODUCT_` 本地前缀；酒店等非商城场景仍按既有补偿口径处理。深大三个项目内原始文档仅作为商城、酒店、CRM 券后续定稿参考：`docs/thirdparty/vendor-specs/shenda-basic-data-api-v1.0.doc`、`docs/thirdparty/vendor-specs/shenda-retail-bill-upload-api-v1.0.doc`、`docs/thirdparty/vendor-specs/shenda-system-api-v1.6.docx`。
- 酒店订单上报深大商品码时，后端会优先读取房型价规 `benefitItems[].shendaGoodsCode`；前端下单入参保持 `hotelId/roomTypeId/ratePlanId` 不变，不需要新增字段。
- 酒店房型价规若在 `benefitItems[]` 配置 `benefitType=ticket`，是否自动拆出 `sceneType=TICKET` 的系统子单由后端开关 `hellokitty.order.hotel-package.ticket-order-enabled` 控制；默认 `false`，当前 UAT 关闭。
- 当上述开关开启时，酒店套票自动生成的门票子单会沿用既有票务履约链路生成票码/二维码；当前开关关闭时，酒店主订单只继续走酒店履约和深大上报，不调用智游宝。
- 酒店主订单退款时，后端会先检查关联门票子单是否已使用；若门票未使用，则级联退掉门票子单后再继续酒店退款。前端仍只需要对酒店主订单发起退款，不要单独对套票子门票发起退款。
- 票务退款先向智游宝退票，再走支付退款和本地库存/履约/订单状态更新；票务退款 payload 不包含 `shenda`，不调用深大退款。非票务退款继续保留现有深大退款上报/补偿逻辑。
- 商米 APK 核销小程序 CRM 券不调用智游宝，核销成功时后端按实际抵扣金额上报深大券订单。
- 支付成功后由 pay-service MQ 推动订单服务确认优惠券、确认库存锁并履约；前端不调用优惠核销接口。
- `OrderRefundRequest` 可传 `refundAmountCent`、`lineNos`、`reason`；不传金额或传 `0` 表示整单退款。套餐单不传 `refundItems`/`lineNos` 仍是整单退，售后不落 `packageRefundItems`；管理端详情会按套餐子项回填 `itemTitle`。只退部分子项时才传 `refundItems`/`packageRefundItems`。

### `OrderSubmitRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `sceneType` | 是 | 默认业务场景一般为 `TICKET` |
| `memberLevel` | 否 | 会员等级 |
| `channel` | 否 | 不传时后端取当前登录平台 |
| `paymentChannel` | 否 | 不传时默认 `WECHAT` |
| `items` | 是 | `OrderSubmitItem[]` |
| `freightAmountCent` | 是 | 运费，单位分，不能小于 0 |
| `selectedCouponNos` | 否 | 用户选择的优惠券编号 |
| `context` | 否 | 业务上下文 |
| `contactName` | 否 | 联系人 |
| `contactPhone` | 否 | 联系电话 |
| `remark` | 否 | 备注 |
| `createPayment` | 否 | 是否同时创建预支付，不传或非 `false` 时会创建 |

`OrderSubmitItem` 字段：`lineNo`、`itemId`、`itemType`、`itemName`、`categoryId`、`brandId`、`unitPriceCent`、`quantity`、`attributes`。

### 促销和支付身份规则

- `POST /api/bff/promotion/quote`：前端不传 `userId`，即使传了也会被 BFF 用当前 token 用户覆盖。
- `POST /api/bff/promotion/quote`、`POST /api/bff/orders/confirm`、`POST /api/bff/orders/unified`：`selectedCouponNos` 为空数组或不传时，只返回当前订单可用券列表，不自动替用户套用任何券；只有前端显式传入券号时，后端才会把对应券参与试算。折扣券 `couponType=PERCENT` 选中后按 `discountPercent` 对匹配商品行打几折，`discountPercent=50` 表示 5 折；`maxDiscountCent` 有值时封顶。
- 前端选券 UI 必须以 `couponNo` 维护选中集合：用户点击券后立即把该券号写入 `selectedCouponNos`，按钮展示 `已选`；刷新 `POST /api/bff/promotion/quote` 或确认单后，若响应 `availableCoupons[].selected=true`，继续展示 `已选`。`GET /api/bff/promotion/coupons/available` 不接收选中券号，不能用该接口返回值覆盖清空本地已选状态。折扣券没有立减金额时，前端应读取 `discountPercent` 展示 5 折，不能因 `discountAmountCent=0` 把可用券过滤掉。
- 订单详情、售后列表和售后进度优惠信息必须优先使用 `selectedCoupons/appliedCoupons/lockedCoupons/releasedCoupons/refundReturnedCoupons` 对象数组展示券名，展示文案取 `displayName || couponName || couponNo`；`selectedCouponNos/appliedCouponNos/refundReturnedCouponNos` 等券号数组只作为提交、跳转和兼容兜底，不能作为新版本首选展示文案。
- `GET /api/bff/promotion/coupons/available`：前端只传业务条件 `sceneType/orderAmountCent/itemIds/skuIds/visitDate/checkInDate/checkOutDate`，当前用户由 BFF 从 token 派生。`itemIds/skuIds` 可重复 query 或逗号分隔；后端按 `promotion_coupon_template.target_scope=ITEM/SKU` 和 `target_ids` 过滤目标商品券，整单券不受影响。管理端券模板若只传 `applicableObjectIds`，后端会在保存时推导并同步真实 `target_scope/target_ids`，不再默认写成 `ORDER`；若模板同时配置多个 `applicableBusinessTypes/applicableSceneTypes`，后端会把同源 `scene_type` 写成 `ALL`，避免多业态券被静默压成首项场景。
- `GET /api/bff/member/coupons`、`GET /api/bff/member/coupon-packages`：前端只传业务过滤条件，当前用户由 BFF 从 token 派生。`member/coupons` 不传 `status` 时默认只返回 `AVAILABLE` 券列表；读取前会把当前 token 用户缺失在 `promotion_member_coupon`、但仍存在于 CRM 券实例表的历史券按用户懒同步。
- `GET /api/bff/promotion/coupons/available`、`POST /api/bff/promotion/coupons/refund-return`：同样先以当前 token 用户做历史 CRM 券懒同步，再继续可用券过滤或退款退券，不要求前端补任何用户标识。
- `POST /api/bff/promotion/coupons/refund-return`：后台券模板若配置 `refundReturnPolicy=returnOnFullRefund/noReturnAfterRedeem/manualReview/partialReturn`，promotion 会按模板真实口径返回 `returnedCouponNos/pendingReviewCouponNos/notReturnedCouponNos`；`refundType=PARTIAL` 时，`returnOnFullRefund` 的券不会自动返还。
- `POST /api/bff/promotion/lock|confirm|release|coupons/claim|coupons/exchange|coupons/refund-return`：前端只传业务字段；BFF 会移除顶层 `userId/memberNo/openId/phone/externalUserId` 后注入当前 token 用户，promotion-service 会校验快照或券资产归属。
- `POST /api/bff/promotion/coupons/exchange` 依赖 promotion-service `promotion_coupon_exchange_code` 真实兑换码表；管理端券码生成/导入会把 `exchangeCode` 同步写入该表，新自有码的 `couponNo` 仅作为内部台账号和历史排查码；没有可用兑换码时返回 `PROMOTION_COUPON_EXCHANGE_NOT_AVAILABLE`，不 mock 兑换成功。BFF/promotion 会把用户输入去掉空格和连字符并转成大写后再匹配，例如 `ab7k-q2mx` 与 `AB7KQ2MX` 等价。
- `POST /api/bff/pay/prepay`：前端不传 `userUuid`、`channelOpenId`、`payerId`；BFF 内部根据 token 写入微信 openId 或支付宝 userId。
- `POST /api/bff/orders/{orderNo}/pay`：前端可传 `appId`，不传时 BFF 回退当前登录态 `appId`；`appId` 会保留原始大小写；`paymentChannel` 不传默认 `WECHAT`。
- `GET /api/bff/pay/payments/{payNo}`：pay-service 会校验支付流水归属当前 token 用户。

### 支付预下单 JSON Map

前端如直接调用 `POST /api/bff/pay/prepay`，常用字段：

- `orderNo`
- `sceneType`：可选，建议传 `TICKET/MALL/HOTEL`；不传时 pay-service 会优先按订单号前缀推断
- `channel`
- `amountCent`
- `subject`
- `description`
- `appId`：建议显式传当前运行小程序 `appId`，pay-service 会优先用它组装微信 JSAPI 下单主体

### `OrderPaymentRequest`

用于 `POST /api/bff/orders/{orderNo}/pay`。

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `paymentChannel` | 否 | 不传时默认 `WECHAT` |
| `appId` | 否 | 当前运行小程序 `appId`；多小程序运行时建议显式传入，BFF 会优先按原始大小写透传给 pay-service |

旧下单接口 `POST /api/bff/orders/submit` 会在 `createPayment` 非 `false` 且应付金额大于 0 时自动创建预支付。票务场景已转入统一创建链路，校验口径与 `POST /api/bff/orders` 一致；新酒店、商城、票务订单建议使用 `POST /api/bff/orders` + `POST /api/bff/orders/{orderNo}/pay`。

## 主要响应对象

| 对象 | 关键字段 |
| --- | --- |
| `PurchaseMenuItemView` | `menuNo`、`sceneType`、`menuName`、`subtitle`、`imageUrl`、`linkType`、`linkTarget`、`priceCent`、`originalPriceCent`、`badgeText`、`sortOrder`、`status`、`holidayAvailable`、`startAt`、`endAt`、`description`、`productType`、`categorySection`、`publishStatus`、`packageItems[]`；套餐子项含 `itemNo/itemType/itemTypeText/itemName/quantity/unitOriginalPriceCent/unitSettlePriceCent/gift/giftText/includes/itemDetails`；`itemDetails[].category` 为饮品/主食/小食/甜品/赠品或券明细，行字段 `name/quantity/unit/text` |
| `BffTicketProductView` | `id`、`productCode`、`title`、`subtitle`、`productType`、`categorySection`、`displaySection`、`admissionMode`、`capacityMode`、`coverImages`、`tags`、`badgeText`、`minPrice`、`maxPrice`、`stockMode`、`saleStartAt`、`saleEndAt`、`dailySaleStartTime`、`dailySaleEndTime`、`visitStartAt`、`visitEndAt`、`blackoutDates`、`entryTimeText`、`entryAddress`、`servicePhone`、`notice`、`refundRule`、`skuRules`、`publishStatus`、`channels`、`effectiveAt`、`expiredAt`、`packageItems[]`、`packageInfo`；仅 `productType=package` 填充套餐子项与 `packageInfo`，其它类型 `packageItems=[]`、`packageInfo=null`。套餐子项含 `unitOriginalPriceCent`/`unitSettlePriceCent`/`gift`/`giftText`/`includes`/`itemDetails`，赠品 `gift=true`、`giftText=赠品`、结算价 0；餐饮/POS 兑换券明细读 `itemDetails` |
| `BffTicketCalendarBatchResponse` | `traceId`、`calendars[].productCode/status/message/days[]`；`days[]` 固定保留 `date/minPriceCent/availableStock/saleStatus/restrictionReason`；请求 `includeSkuInventory=true` 时额外返回 `skuInventories[]`，字段为 `skuId`、`variantCode`、`priceCent`、`totalStock`、`soldStock`、`lockedStock`、`availableStock`、`publishStatus`、`saleStatus`、`restrictionReason`、`timeSlot` |
| `CmsResourceSlotView` | `slotNo`、`sceneType`、`pageCode`、`slotCode`、`slotName`、`imageUrl`、`mobileImageUrl`、`linkType`、`linkTarget`、`sortOrder`、`status`、`holidayAvailable`、`startAt`、`endAt`、`description` |
| `Map<String, List<BffMiniProgramAdConfigView>>` | key 为 `slotCode`，value 为资源位下广告数组；首页聚合和单资源位列表都统一返回该结构；资源位启用但暂无广告时返回空数组，整页无可展示资源位时返回 `{}` |
| `BffMiniProgramAdConfigView` | `id`、`adNo`、`slotCode`、`slotName`、`adName`、`title`、`subTitle/subtitle`、`content`、`badgeText`、`imageUrl`、`imageUrls`、`backgroundImage/materialImage/iconImage`、`jumpType`、`jumpTarget`、`jumpPath`、`jumpMiniProgramAppId/jumpAppId`、`jumpUrl`、`jumpCustomValue`、`jumpParams`、`detailAdNo`、`sortOrder`、`richText/richTextHtml`、`extraPayload` |
| `BffMiniProgramAdConfigDetailView` | 继承广告基础展示字段，包含独立的 `adName/title`，并返回 `richText/richTextHtml` 详情内容；`adNo`、`detailAdNo`、`jumpUrl`、`jumpParams` 和首页聚合保持同口径 |
| `MiniProgramAdPageView` | `id`、`pageCode`、`pageName`、`status`、`sortOrder`、`operator`、`fieldConfig`、`createdAt`、`updatedAt` |
| `MiniProgramPageSlotAdsView` | `id`、`slotNo`、`slotCode`、`slotName`、`pageId`、`pageCode`、`pageName`、`status`、`sortOrder`、`fieldConfig`、`operator`、`description`、`ads` |
| `MiniProgramAdView` | `id`、`adNo`、`adCode`、`adName`、`pageId/pageCode/pageName`、`slotId/slotCode/slotName`、`title`、`subtitle`、`content`、`badgeText`、`richText/richTextHtml`、`imageUrl/mobileImageUrl`、`backgroundImage/materialImage/iconImage`、`jumpType`、`jumpTarget`、`jumpPath`、`jumpAppId`、`jumpUrl`、`jumpCustomValue`、`status`、`sortOrder`、`effectiveAt`、`expiredAt`、`operator`、`description` |
| `MiniProgramMemberStatusResponse` | `memberLoggedIn`、`memberInfo`；`memberInfo` 只含会员基础信息和手机号，不包含会员 ID、openId 或支付宝 userId |
| `MiniProgramPhoneAuthorizeResponse` | `platform`、`phoneNumber`、`purePhoneNumber`、`countryCode`、`profile` |
| `BffImageUploadResponse` | `imageUrl` |
| `BffCrmMemberProfileView` | `nickName`、`avatarUrl`、`phone`、`idCardNo`、`birthday`、`gender`、`regionCode`、`regionName`、`carPlateNo`、`onlineStoreUrl`、`levelCode`、`levelName`、`growthValue`、`couponCount`、`favoriteCount`、`status`；不包含 `memberNo/platform/appId/externalUserId` |
| `BffCrmMemberAddressView` | `addressNo`、`contactName`、`phone`、`provinceName`、`cityName`、`districtName`、`detailAddress`、`defaultAddress`、`status`；不包含 `memberNo` |
| `BffCrmMemberCodeView` | `qrContent`、`legacyBound`、`updatedAt`；其中 `qrContent` 为 30 秒轮换的 `MEMBER_CODE_TOKEN:*`，`updatedAt` 为当前二维码时间片起点；不包含 `memberNo/legacyMemberNo` |
| `BffCrmLegacyMemberBindView` | `phone`、`bound`、`message`、`updatedAt`；不包含 `memberNo/legacyMemberNo` |
| `CrmEntryConfigItemView` | `itemNo`、`itemType`、`itemName`、`subtitle`、`imageUrl`、`linkType`、`linkTarget`、`priceCent`、`pointsCost`、`stockAvailable`、`badgeText`、`tagText`、`sortOrder`、`status`、`templateNo`、`couponTemplateId`、`exchangeCode`、`couponQuantity` |
| `BffHotelProfileView` | `hotelId`、`hotelName`、`label`、`heroTitle`、`heroSubtitle`、`address`、`areaText`、`latitude`、`longitude`、`introText/introRichText`、`phoneNumber`、`galleryImages`、`checkInTimeText`、`checkOutTimeText`、`bookingWindowDays`、`maxNights`、`maxRooms`、`channels`、`effectiveAt`、`expiredAt` |
| `BffHotelRoomView` | `roomTypeId`、`hotelId`、`kind`、`inventoryType`、`titleTemplate`、`subtitleTemplate`、`imageUrl`、`galleryImages`、`floorText`、`areaText`、`bedText`、`breakfastText`、`baseAdultCount`、`baseChildCount`、`maxAdultCount`、`maxChildCount`、`capacityText`、`includeText`、`facilityTags`、`filterKeys`、`sortOrder`、`ratePlans` |
| `BffHotelInventoryDayView` | `inventoryId`、`hotelId`、`hotelName`、`roomTypeId`、`roomTypeTitle`、`ratePlanId`、`ratePlanTitle`、`date`、`price`、`marketPrice`、`totalStock`、`soldStock`、`lockedStock`、`availableStock`、`safetyStock`、`saleStatus`、`stopSell`、`closedToArrival`、`closedToDeparture`、`minLos`、`maxLos`、`restrictionReason` |
| `BffHotelDetailResponse` | `profile` 为 `BffHotelProfileView`；`rooms` 为 `List<BffHotelRoomView>` |
| `BffOrderView` | `orderNo`、`sceneType`、`orderStatus`、`paymentChannel`、`channel`、`originalAmountCent`、`discountAmountCent`、`payableAmountCent`、`quoteSnapshotNo`、`promotionSnapshotNo`、`payNo`、`paymentStatus`、`selectedCouponNos`、`appliedCouponNos`、`lockedCouponNos`、`releasedCouponNos`、`refundReturnedCouponNos`、`selectedCoupons[]`、`appliedCoupons[]`、`lockedCoupons[]`、`releasedCoupons[]`、`refundReturnedCoupons[]`、`rejectedCoupons[]`、`items`、`ticketVouchers`、`annualCards`、`paidAt`、`payExpireAt`、`createdAt`、`orderType`、`parentOrderNo`、`qrDisplayStatus`、`packageDetail`、`packageItems[]`、`packageItemCount`、`packageFulfilledCount`；不包含 `userId`。套餐主单 `orderType=package`、`parentOrderNo` 为空；列表只返回该主单，不返回真实子单。套餐主码 `qrDisplayStatus=ACTIVE/GRAY`，全部伪子项核销后置灰。`packageItems[]` 与 `packageDetail.items[]`/`packageDetail.packageItems[]` 同一批伪子单，和控制台同一概念：`subOrderNo/pseudoSubOrder/itemTypeText/fulfillmentTypeText/status/statusText/trackText/qrDisplayStatus/qr/codeImage/qrImage/qrCodePayload/product/detailKind/detailPath`；`items[]` 仍只有主套餐一行 |
| `BffOrderView.packageItems[]` | 仅跨业态套餐 `orderType=package` 有值，和控制台同一概念。真实订单只有 1 条，伪子单号 `subOrderNo={主单号}#{itemNo}`。每项：`subOrderNo`、`pseudoSubOrder=true`、`itemNo`、`lineNo`、`itemType`、`itemTypeText`、`itemName`、`quantity`、`usedQuantity`、`unitOriginalPriceCent`、`unitSettlePriceCent`、`gift`、`giftText`、`giftLabel`、`fulfillmentType`、`fulfillmentTypeText`、`verifySource`、`verifySourceText`、`status`=`UNUSED/PARTIAL/USED/FAILED/REFUNDING/REFUNDED`、`statusText`、`canUse`、`canRefund`、`canRefundText`、`refundAmountCent`、`trackText`、`qrDisplayStatus`、`qrCodePayload`、`codeImage`、`qrImage`、`qr.{source,qrCodePayload,codeImage,qrImage,displayStatus}`、`couponNo`、`productCode`、`detailKind`=`COUPON/TICKET/SERVICE`、`detailPath`、`couponDetailPath`、`productDetailPath`、`product{...}`。赠品 `gift=true`、`giftText/giftLabel=赠品`、`unitSettlePriceCent=0`、`canRefund=false`。餐饮/POS 兑换券另回 `includes`/`itemDetails`。主单已退或子项已退时 `statusText=已退款`、`qrDisplayStatus=GRAY`、`canUse=false`。`packageDetail.notice/refundRule` 回传后台预定与退改文案。家庭套餐标题展示「家庭套餐」。券项 `qr.source=COUPON`；门票/APK 共用主码 `qr.source=PARENT_TICKET`。列表不带码图，详情带码图。不要把这些伪子项混进 `items[]` |
| `BffOrderView.items[]` | 每项包含 `lineNo/itemId/itemType/itemName/categoryId/brandId/unitPriceCent/quantity/amountCent/attributes`；`attributes.imageUrl`、`attributes.imageSrc`、`attributes.mainImageUrl` 均为订单商品展示图，票务取票种首张封面，商城取 SKU 图优先再取商品主图，酒店取房型图优先再取房型图库首图；历史订单快照缺图时后端会按当前后台配置动态回填。套餐主单这里仍只有主商品一行 |
| `ticketVouchers[]` | 仅票务订单有值；普通智游宝票按单张票返回数组项，字段结构含 `source`、`orderCode`、`subOrderCode`、`ticketCode`、`voucherCode`、`codeImage`、`qrImage`、`qrCodeUrl`、`qrCodePayload`、`ticketStatus`、`usedNum`、`totalNum`、`codeScanEnabled`、`codeImageDisabled`、`rawFields`，其中智游宝项只使用 `codeImage/qrImage` 展示供应商图片，文本票码与二维码 URL/Payload 为空。退款态按组成分流：整单退款时快速通+门票/年卡混合单保留码图，`ticketStatus` 为中文 `退款中` 或 `REFUNDED`（兼容小程序现有灰显）；纯门票/纯年卡整单退款清空码图隐藏二维码。`PART_REFUNDED`/按行部分退时仅已退履约标 `REFUNDED`/`退款中` 并灰显，未退履约保持原状态与码图可扫。订单项快照 `productType=doubleDay` 的对应元素整条不返回，纯双日票订单为空数组，混合订单保留其他票；双日票也不发起智游宝二维码补查。快速通 `LOCAL_FAST_PASS_VOUCHER` 不要求 `codeImage` 必有 |
| `annualCards[]` | 仅年卡票务订单有值；字段含 `cardId`、`cardNo`、`orderNo`、`orderItemNo`、`productCode`、`productName`、`skuId`、`skuName`、`status`、`statusText`、`holderName`、`holderMobileMasked`、`holderIdCardMasked`、`validFrom`、`validTo`、`activatedAt`、`entryMethods`、`usageInstructionHtml`；手机号和证件号只返回脱敏展示值；年卡不进入门票二维码图片校验，也不要求 `ticketVouchers[]` 有值 |
| `OrderStatusSnapshotView` | `orderNo`、`sceneType`、`orderStatus`、`paymentStatus`、`fulfillmentStatus`、`refundStatus`、`aftersaleStatus`、`logisticsStatus`、`reviewStatus`、`payNo`、`version`、`updatedAt`、`ticketVoucherVersion`、`ticketVouchersSummary[]`、`orderType`、`qrDisplayStatus`、`packageSummary={allFulfilled,fulfilledCount,itemCount}`；双日票摘要的 `ticketCode/voucherCode` 为空，只保留状态和使用次数，且该结构不含二维码图片字段 |
| `OrderSceneType` | 枚举值：`TICKET` 票务订单、`MALL` 商城订单、`HOTEL` 酒店订单 |
| `OrderConfirmResponse` | `sceneType`、`channel`、`paymentChannel`、`items`、`originalAmountCent`、`freightAmountCent`、`discountAmountCent`、`freightDiscountCent`、`payableAmountCent`、`quoteSnapshotNo`、`promotionQuote`、`context`、`warnings`、`confirmedAt` |
| `BffOrderCreateResponse` | `order`、`confirmation`、`promotionLock` |
| `BffOrderPaymentResponse` | `order`、`prepay`；支付时 `prepay.payNo` 为支付流水号，`prepay.paymentParams` 为小程序拉起微信支付参数 |
| `OrderOperationResponse` | `orderNo`、`operation`、`status`、`message`、`data`、`operatedAt` |
| `PromotionMemberCouponsResponse` | `sceneType`、`status`、`coupons`、`statusCounts`；不包含当前用户标识 |
| `PromotionCouponAssetView` | `couponNo`、`templateNo`、`couponName`、`sceneType`、`couponType`、`thresholdAmountCent`、`discountAmountCent`、`discountPercent`、`maxDiscountCent`、`status`、`reason`、`issuedAt`、`validStartAt`、`validEndAt`、`lockedAt`、`usedAt`、`source`、`sourceName`、`packageNo`、`lockedOrderNo`、`usedOrderNo`、`refundReturnStatus`；不包含当前用户标识 |
| `PromotionCouponView` | `couponNo`、`templateNo`、`couponName`、`sceneType`、`couponType`、`thresholdAmountCent`、`discountAmountCent`、`discountPercent`、`maxDiscountCent`、`targetScope`、`targetIds`、`status`、`selected`、`reason`、`validEndAt`、`available`、`unavailableReason`、`discountAmount`、`priority`、`mutexGroup`；出现在 `GET /api/bff/promotion/coupons/available` 和 `POST /api/bff/promotion/quote` 的 `availableCoupons[]`；折扣券 `couponType=PERCENT` 的 `discountPercent=50` 表示 5 折，`discountAmountCent` 仍为模板面额 |
| `PromotionCouponPackagesResponse` | `sceneType`、`packages`、`claimablePackages`；`packages[]` 是会员已拥有券包实例，字段含 `packageNo/packageId/packageName/packageStatus/sceneType/source/sourceName/claimedAt/validEndAt/totalCount/availableCount/usedCount/expiredCount/packageItems[]`；`packageItems[]` 含 `couponNo/templateNo/couponName/sceneType/couponType/status/reason/issuedAt/validStartAt/validEndAt/lockedAt/usedAt/source/sourceName/refundReturnStatus`；`claimablePackages[]` 保留旧可领取模板包结构 |
| `PromotionCouponTemplateView` | `templateNo`、`templateName`、`sceneType`、`couponType`、`thresholdAmountCent`、`discountAmountCent`、`issueStartAt`、`issueEndAt`、`validStartAt`、`validEndAt`、`totalStock`、`issuedStock`、`remainingStock`、`perUserLimit`、`claimedCount`、`claimable`、`reason` |
| `PromotionCouponClaimResponse` | `coupon`，结构为 `PromotionCouponAssetView` |
| `PromotionCouponRefundReturnResponse` | `orderNo`、`refundNo`、`returnedCount`、`returnedCouponNos`、`operatedAt` |

## 当前公开接口

截至 2026-06-30，BFF 小程序前端业务公开接口有：

- `POST /api/bff/auth/mini-program/login`
- `POST /api/bff/auth/refresh`
- `GET /api/bff/content/mini-program/park-guide`
- `GET /api/bff/content/mini-program/ads`
- `GET /api/bff/content/mini-program/slots/{slotCode}/ads`
- `GET /api/bff/content/mini-program/ads/{id}`

除以上公开接口外，`/api/bff/**` 小程序业务接口均不在公开白名单中，必须携带 `Authorization: Bearer <accessToken>`。其中 `GET` 接口只校验登录态，不需要签名；`POST`、`PUT`、`PATCH`、`DELETE` 默认同时需要签名。当前免签名例外是 `POST /api/bff/files/images`、`POST /api/bff/orders/{orderNo}/confirm-receive`、`POST /api/bff/tickets/products/calendar-batch` 和 `POST /api/bff/tickets/checkout/available-dates`。

小程序酒店读取规则：

- 前端先调用 `GET /api/bff/hotels`、`GET /api/bff/hotels/{hotelId}`、`GET /api/bff/hotels/{hotelId}/rooms` 或 `GET /api/bff/hotels/{hotelId}/inventory` 获取 `hotelId`、`roomTypeId`、`ratePlanId` 和日期房态。
- 前端不直接调用 `/api/admin-config/hotel/**` 或 `/api/admin-config/mini-program/hotels/**`；这些是管理后台接口和 BFF 内部读取接口。
- 酒店最终价格、连续日期库存、优惠券可用性和库存锁定以 `POST /api/bff/orders/confirm` 与 `POST /api/bff/orders` 为准，列表和房态接口只负责展示可选项。
- 酒店下单 `OrderUnifiedRequest.sceneType` 固定传 `HOTEL`；`items[].itemId=hotelId`，`items[].skuId=ratePlanId`，`items[].attributes.roomTypeId/checkInDate/checkOutDate` 必填，`selectedCouponNos` 可传用户选择的优惠券编号。
- 若酒店价规是含票套票，前端仍按普通酒店订单提交 `hotelId/roomTypeId/ratePlanId/checkInDate/checkOutDate`；是否在支付成功后自动拆出门票子单由后端开关控制，不新增前端入参。
- 当前 UAT 开关默认关闭，所以酒店套票不会额外产出 `TICKET` 子单，也不会生成智游宝门票二维码；后续若业务开启该开关，再按自动拆单链路产出门票子单。

小程序广告公开读取规则：

- `GET /api/bff/content/mini-program/ads?pagecode=index` 只返回 `status=enabled` 的页面、资源位和广告；`data.page`、`data.slots` 不再返回，默认直接输出 `slotCode -> ads[]` 的 map。
- `GET /api/bff/content/mini-program/ads?pagecode=index` 在广告页不存在、停用、无启用资源位或当前无可见广告时返回 `200 + {}`，不返回裸 500。
- `GET /api/bff/content/mini-program/slots/{slotCode}/ads` 返回 `{slotCode: ads[]}`；资源位存在但无可见广告时返回 `{slotCode: []}`，资源位不存在、停用或所属页面停用时也返回 `200 + {slotCode: []}`，不再把列表页打成 500。
- `GET /api/bff/content/mini-program/ads/{id}` 返回统一 `BffMiniProgramAdConfigDetailView`；`id` 兼容 `ad.id/adNo/detailAdNo`，不可见广告统一返回 `BFF_MINI_PROGRAM_AD_NOT_VISIBLE`。
- 广告必须满足当前时间在 `effectiveAt <= now <= expiredAt` 范围内；时间为空时视为不限制对应边界。
- `jumpType` 支持 `currentMiniProgram`、`otherMiniProgram`、`h5`、`custom`。
- 时间字段返回 `YYYY-MM-DD HH:mm:ss`。
- 广告图片字段语义：`backgroundImage/materialImage/iconImage` 为独立运营图片字段；旧数据缺独立列时后端分别兼容回退 `imageUrl/mobileImageUrl/imageUrl`。详情页头图应优先读取 `backgroundImage`，列表和入口卡片可按资源位规则读取 `materialImage/iconImage`。

小程序首页资源位读取补充：

- 首页只按 `data[slotCode]` 读取资源位数组。当前首页运营资源位包括 `index_top_banner`、`index_nav_grid`、`index_schedule`、`index_hot_project`、`index_activity`、`index_recommend`、`index_play_life`。
- `index_nav_grid` 图标和跳转以配置返回为准。前端不得用热玩、活动或推荐配置覆盖底部导航、首页 icon 或原有跳转路径。
- `index_hot_project` 用于首页热玩榜单和“查看全部”列表页。卡片按 `sortOrder` 排序；`jumpParams.legacyType=ride|show` 区分游乐设施和演出，列表页需要恢复 `游乐设施/演出` Tab 并按该字段过滤；`jumpParams.likeCount` 为旧后台人气/点赞数基础值加真实喜欢记录数后的展示总数，与详情喜欢状态接口 `likeCount` 保持一致。
- `index_hot_project` 卡片只展示接口返回的标题、图片、排序角标和必要的点赞数。`subTitle/subtitle`、`content`、`badgeText` 为空或 `null` 时前端不要渲染副标题、状态、占位文案或空白行。
- `index_hot_project` 详情页读取 `GET /api/bff/content/mini-program/ads/{id}`。详情只使用接口返回的基础字段和 `richText/richTextHtml`；当 `richText/richTextHtml` 为空时不要追加旧 mock 图片或额外说明图。
- `index_schedule` 首页卡片展示 `imageUrl`、`title`、`subTitle/subtitle`。节目单详情页只渲染广告详情接口返回的 `richText/richTextHtml`，图片需要 `max-width: 100%` 或等效样式，避免在小程序 WebView 内横向溢出。
- `index_activity` 和 `index_recommend` 用于首页精选活动和精彩推荐。卡片、列表和详情都以配置返回的 `title`、`imageUrl/materialImage`、`subTitle/subtitle`、`description`、`richText/richTextHtml` 为准，不再使用前端 mock 数据；展示文案建议按 `subTitle/subtitle -> badgeText -> content -> description` 兜底读取，全部为空时不要渲染副标题、状态标签或占位空行。
- `index_activity` 当前生产只有 1 条“丛林大冒险”。首页卡片点击和“查看全部”点击必须进入同一个广告详情；当前资源位只有 1 条可见广告时，“查看全部”不要先进入列表页再二次点击。
- `index_play_life` 用于首页“玩转乐园”，按 `sortOrder` 展示“吃/住/行/游/购/娱/商/学/情”9 条旧首页配置；卡片点击仍按广告跳转字段处理，不能回退本地 mock。
- `GET /api/bff/content/mini-program/slots/{slotCode}/ads` 用于“查看全部”页直接读取单个资源位，返回结构仍是 `{slotCode: ads[]}`；前端需要从该 key 下取数组。
- `jumpType=custom` 且 `jumpTarget=ad:detail` 时，前端打开现有广告详情页并传 `id`，再通过 `GET /api/bff/content/mini-program/ads/{id}` 获取详情内容。
