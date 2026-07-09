# 管理后台优惠券实例闭环接口补齐

- 日期：2026-06-13
- 影响端：后端管理平台、hkp-admin
- 影响模块：`hellokitty-park-admin-config-service`
- 后端分支：`uat`

## 变更摘要

- `GET /api/admin-config/marketing/coupon-instances` 新增真实过滤参数：`activityId`、`packageNo`、`orderNo`、`businessType`。
- `GET /api/admin-config/marketing/coupon-instances/{couponNo}` 合并 `crm_member_coupon_instance.extra_payload`，返回活动、券包、订单、核销、退款返还和操作流水字段。
- 新增 `GET /api/admin-config/marketing/coupon-package-instances` 和 `GET /api/admin-config/marketing/coupon-package-instances/{packageNo}`，按真实 CRM 券实例 `packageNo` 聚合券包实例，不返回 mock 数据。
- 券包赠送生成会员券实例时，后端提前生成 `packageNo` 并写入包内券实例，同时写入 `batchId`、`issueTaskId`、`sourceName`、`operatorName`、`operationRecords`。

## 接口契约

| 方法 | Path | 请求 | 响应 |
| --- | --- | --- | --- |
| GET | `/api/admin-config/marketing/coupon-instances` | `keyword?`, `couponStatus/status?`, `memberNo?`, `couponTemplateId?`, `batchId?`, `issueTaskId?`, `activityId?`, `packageNo?`, `source?`, `orderNo?`, `businessType?`, `page/current?`, `size/pageSize?` | `PageResult<MarketingRecord>` |
| GET | `/api/admin-config/marketing/coupon-instances/{couponNo}` | path `couponNo` | `MarketingRecord` |
| GET | `/api/admin-config/marketing/coupon-package-instances` | `keyword?`, `memberNo?`, `packageNo?`, `packageId/couponPackageId?`, `source?`, `packageStatus?`, `page/current?`, `size/pageSize?` | `PageResult<MarketingRecord>` |
| GET | `/api/admin-config/marketing/coupon-package-instances/{packageNo}` | path `packageNo` | `MarketingRecord` |

券实例响应新增或稳定返回字段：

- `couponTemplateName`
- `activityId`
- `activityName`
- `packageNo`
- `packageId`
- `packageName`
- `sourceName`
- `orderNo`
- `businessType`
- `storeName`
- `posTerminalId`
- `deviceId`
- `operatorName`
- `refundReturnStatus`
- `operationRecords`
- `createdAt`
- `updatedAt`

券包实例响应字段：

- `packageNo`
- `packageId`
- `packageName`
- `memberNo`
- `memberName`
- `memberPhone`
- `source`
- `sourceId`
- `sourceName`
- `couponNos`
- `packageStatus`
- `claimAt`
- `expiredAt`
- `operationRecords`
- `couponInstanceCount`
- `redeemedCouponCount`

## 前端影响

- hkp-admin 可恢复按 `activityId/packageNo/orderNo/businessType` 查询会员券实例。
- 券包实例页或券包详情下钻可调用 `coupon-package-instances` 查询包内券号。
- 前端仍不需要提交会员内部 ID；手机号继续由后端脱敏返回。
- 空态返回 `total=0,list=[]`，不存在的 `couponNo/packageNo` 返回稳定业务错误。

## 验证

- 本地编译：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- Java SQL leak scan：本次触达 Java 文件未新增业务 SQL，SQL 均在 `MarketingAdminMapper.xml`。
- 全量前端 service URL 对后端 controller 路由比对：`FRONTEND_UNIQUE=156`，`BACKEND_UNIQUE=366`，`MISSING_TOTAL=0`。
- UAT 发布：提交 `0a33cfe` 已通过服务器侧 Jenkins job shell fallback 随 `admin-config` 发布；`admin-config` health 为 `UP`。
- UAT OpenAPI：运行时已包含 `coupon-instances`、`coupon-instances/{couponNo}`、`coupon-package-instances`、`coupon-package-instances/{packageNo}`。
- UAT 鉴权：匿名访问券实例和券包实例接口返回 `401 ADMIN_AUTH_TOKEN_MISSING`，未放开管理端保护。
