# 管理后台优惠券实例运营包

- 日期：2026-06-13
- 影响端：后端管理平台、hkp-admin
- 影响模块：`hellokitty-park-admin-config-service`
- 后端分支：`uat`

## 变更摘要

- 新增 `GET /api/admin-config/marketing/coupon-instances/statistics`，按券实例列表同一套过滤条件统计真实 CRM 券实例状态分布。
- 新增 `PATCH /api/admin-config/marketing/coupon-instances/{couponNo}/operation`，支持券实例作废、标记过期、释放锁定。
- 新增 `GET /api/admin-config/marketing/coupon-instances/{couponNo}/verify-history`，读取 `admin_coupon_verification` 核销流水。
- 新增 `POST /api/admin-config/marketing/coupon-instances/export`，创建 queued 导出任务并落库筛选快照、列配置和当前匹配总数。
- 新增 `GET /api/admin-config/marketing/member-coupon-assets`，按会员聚合 CRM 券实例资产。
- 新增 `POST /api/admin-config/marketing/member-coupon-assets/{memberNo}/grant`，基于真实会员档案创建 CRM 发券任务、收件人和会员券实例。

## 接口契约

| 方法 | Path | 请求 | 响应 |
| --- | --- | --- | --- |
| GET | `/api/admin-config/marketing/coupon-instances/statistics` | query 同 `coupon-instances` 列表过滤参数 | `MarketingRecord` |
| PATCH | `/api/admin-config/marketing/coupon-instances/{couponNo}/operation` | `operationType=void/expire/unlock`, `remark?`, `operator?` | `MarketingRecord` |
| GET | `/api/admin-config/marketing/coupon-instances/{couponNo}/verify-history` | `page/current?`, `size/pageSize?` | `PageResult<MarketingRecord>` |
| POST | `/api/admin-config/marketing/coupon-instances/export` | `filters?`, `columns?`, `exportFormat=xlsx/csv`, `operator?` | `MarketingRecord` |
| GET | `/api/admin-config/marketing/member-coupon-assets` | `keyword?`, `couponStatus/status?`, `memberNo?`, `couponTemplateId?`, `source?`, `businessType?`, `page/current?`, `size/pageSize?` | `PageResult<MarketingRecord>` |
| POST | `/api/admin-config/marketing/member-coupon-assets/{memberNo}/grant` | `couponTemplateId/templateId`, `batchId?`, `sendNumber/quantity/count?`, `couponItems?`, `operator?`, `remark?` | `MarketingRecord` |

## 响应字段

`statistics` 返回：

- `totalCount`
- `availableCount`
- `lockedCount`
- `usedCount`
- `redeemedCount`
- `expiredCount`
- `voidedCount`
- `activeCount`
- `memberCount`
- `packageCount`
- `redeemRate`

`operation` 返回更新后的券实例详情，`operationRecords` 追加本次运营动作。

`verify-history` 返回：

- `verificationNo`
- `couponCode`
- `couponName`
- `status`
- `operatorName`
- `deviceNo`
- `vendorCode`
- `vendorMessage`
- `vendorTransaction`
- `vendorReference`
- `message`
- `recordedAt`

`member-coupon-assets` 返回：

- `memberNo`
- `memberName`
- `memberPhone`
- `totalCount`
- `availableCount`
- `lockedCount`
- `usedCount`
- `redeemedCount`
- `expiredCount`
- `voidedCount`
- `activeCount`
- `latestCouponNo`
- `latestClaimAt`
- `latestUsedAt`
- `latestExpiredAt`

`grant` 返回：

- `taskId`
- `memberNo`
- `memberName`
- `memberPhone`
- `couponNos`
- `successCount`
- `failCount`
- `skippedCount`
- `taskStatus`
- `syncStatus`

## 行为和错误码

- 管理后台认证和权限仍由 admin gateway/console permission layer 负责；本次没有改 mini-program JWT、签名或 public path。
- `operationType=void/expire` 仅允许当前 `AVAILABLE/LOCKED` 的券实例；`operationType=unlock` 仅允许当前 `LOCKED` 的券实例。
- 已使用券不允许通过该运营接口伪造回退；跨订单退款返还、真实订单核销仍由订单/核销链路产生。
- 券实例不存在返回 `ADMIN_MARKETING_COUPON_INSTANCE_NOT_FOUND`。
- 不支持的运营动作返回 `ADMIN_MARKETING_COUPON_INSTANCE_OPERATION_INVALID`。
- 当前券状态不允许操作返回 `ADMIN_MARKETING_COUPON_INSTANCE_OPERATION_NOT_ALLOWED`。
- `exportFormat` 只支持 `xlsx/csv`，否则返回 `ADMIN_MARKETING_EXPORT_FORMAT_INVALID`。
- 会员不存在或停用返回 `ADMIN_MARKETING_MEMBER_NOT_FOUND`。
- 单次会员发券超过 P0 同步上限返回 `ADMIN_MARKETING_MEMBER_COUPON_GRANT_TOO_LARGE`。

## 前端影响

- hkp-admin 可直接接入 6 个后台营销优惠券实例运营接口，不需要 mock。
- 导出接口只创建 queued 任务，不会立即返回下载地址；前端应展示任务状态或等待后续导出任务列表/下载能力。
- 手机号继续脱敏返回；管理端不读取 `openId/externalUserId/memberId`。

## 验证

- 本地编译：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- 定向测试：`~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过。
- XML 校验：`xmllint --noout hellokitty-park-admin-config-service/src/main/resources/mapper/MarketingAdminMapper.xml` 通过。
- Java SQL leak scan：本次触达 Java 文件无业务 SQL，SQL 均在 `MarketingAdminMapper.xml` 和 `V37__create_admin_marketing_coupon_export_task.sql`。
- UAT 发布：提交 `0a33cfe` 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config`、`promotion`、`bff`；`admin-config` health 为 `UP`。
- UAT OpenAPI：运行时已包含 `/api/admin-config/marketing/coupon-instances/statistics`、`/api/admin-config/marketing/coupon-instances/{couponNo}/operation`、`/api/admin-config/marketing/coupon-instances/{couponNo}/verify-history`、`/api/admin-config/marketing/coupon-instances/export`、`/api/admin-config/marketing/member-coupon-assets`、`/api/admin-config/marketing/member-coupon-assets/{memberNo}/grant`。
- UAT 鉴权：匿名 `GET /api/admin-config/marketing/coupon-instances/statistics?page=1&pageSize=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
