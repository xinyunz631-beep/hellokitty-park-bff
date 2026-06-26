# 管理端会员档案高级筛选和导出筛选复用

日期：2026-06-26

影响端：后端管理平台、hkp-admin

## 背景

前端契约源 `hkp-admin@feature/admin-business-platform:docs/codex/admin-api-requirements/admin-export-async-and-member-query-required-2026-06-26.md` 要求会员档案列表补注册时间、最近消费、入会门店、有无手机号和购买行为筛选，并要求会员导出复用同一筛选快照。

## 后端变更

- `GET /api/admin-config/members/profiles` 新增 query：
  - `registeredStartAt/registeredEndAt`
  - `lastPaidStartAt/lastPaidEndAt`
  - `joinStoreId`
  - `hasPhone`
  - `hasPurchasedTicket/hasPurchasedFastPass/hasPurchasedAnnualCard`
  - `purchaseStartAt/purchaseEndAt`
- `ProfileView` 列表字段补充：
  - `joinStoreDisplay`
  - `lastPaidAt`
  - `ticketPurchaseCount/fastPassPurchaseCount/annualCardPurchaseCount`
  - `hasPurchasedTicket/hasPurchasedFastPass/hasPurchasedAnnualCard`
- `POST /api/admin-config/members/exports` 和 `/members/profiles/export` 的 `profile/asset` 导出复用会员列表同源筛选，不再只按 `keyword/status`。
- 会员导出创建任务落库状态统一为 `queued`，后台实际开始处理后再切 `processing`。

## 前端影响

- 会员档案页可以直接把高级筛选参数透传给后端，不要在当前页数据上本地模拟筛选。
- 同一筛选条件创建导出任务时，把这些字段放入 `filters`；后端会按同一范围生成文件。
- 创建导出任务返回 `queued` 代表任务已提交，文件完成后再从下载中心或任务文件接口下载。

## 鉴权

- 管理端接口仍走控制台登录态：`Authorization: Bearer <accessToken>`。
- 不使用小程序 BFF JWT，也不需要 BFF 请求签名头。

## 错误码

- 新增 `ADMIN_MEMBER_QUERY_TIME_RANGE_INVALID`：同一筛选时间窗口中结束时间不晚于开始时间。

## 验证

- 本地 `admin-config -am compile` 通过。
- 定向 `MemberAdminRepositoryTest` 被当前模块既有 testCompile 缺口挡住：`InternalMiniProgramTicketControllerTest`、`CouponVerificationServiceTest` 等引用已迁移/不存在类，未进入本次测试执行。
- 本轮不新增 Flyway/SQL；复用 `crm_member_profile`、`park_order`、`park_order_item`、`park_order_fulfillment`、`park_order_refund` 等现有表。

## 待发布

- 需要发布 `admin-config`。
