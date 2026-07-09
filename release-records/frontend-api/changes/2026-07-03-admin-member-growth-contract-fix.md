# 后台游客增长会员链路契约修复

## 基本信息

- 日期：2026-07-03
- 分支：uat -> prod
- 提交：随本次后端提交
- 发布环境：生产待发布
- 影响端：后端管理平台
- 变更类型：字段变更 / 行为变更

## 变更摘要

修复会员详情券包口径和收货地址搜索口径：会员详情 `couponPackages` 只返回真实券包实例，单券继续落在 `couponHoldings`；地址列表 keyword 支持会员注册手机号命中关联收货地址。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/admin-config/members/profiles/{memberNo}` | `couponPackages` 会按 `packageNo/packageId/source_task_no/coupon_instance_no` 兜底聚合，可能把单券号、兑换号、任务号冒充券包号 | `couponPackages` 只按 `crm_member_coupon_instance.extra_payload.packageNo` 聚合真实券包实例；单券不再进入券包列表 | 详情页券包区域使用 `packageNo/packageInstanceId/memberNo/couponNos/couponInstanceCount/packageStatus` 等字段展示 |
| GET | `/api/admin-config/members/addresses` | `keyword` 可查地址会员号、会员昵称、收货手机号、联系人，但不查会员注册手机号 | `keyword` 同时匹配会员注册手机号 `crm_member_profile.phone` | 可直接用会员注册手机号搜索关联地址 |

## 请求变化

- 新增字段：无。
- 删除字段：无。
- 必填变化：无。
- Header/鉴权变化：无。

## 响应变化

- 新增字段：`couponPackages[]` 新增 `packageInstanceId`、`packageId`、`memberNo`、`source`、`sourceId`、`sourceName`、`couponNos`、`couponInstanceCount`、`redeemedCouponCount`、`claimAt`、`expiredAt`、`packageStatus`。
- 删除字段：无；原 `packageNo/packageName/brandName/changedAt/status/sourceActivityName` 保留。
- 业务码/错误码：无变化。
- 数据行为：`couponPackages` 不再用 `taskId/couponNo` 兜底生成包号；没有真实 `extra_payload.packageNo` 的券实例只出现在 `couponHoldings`。

## 前端改造

- 是否需要改造：建议前端展示层切到真实券包字段。
- 改造点：券包列表优先使用 `packageInstanceId || packageNo` 作为实例号，使用 `couponNos/couponInstanceCount` 展示包内券组成。
- 兼容策略：旧字段保留，已存在的单券展示继续读 `couponHoldings`。

## 验证记录

- 环境：本地后端源码。
- 请求：未连生产数据，不做生产数据修复。
- 结果：`admin-config` 主代码编译通过；新增 mapper/repository 最小测试通过。
- 备注：模块内存在无关测试源码编译失败，已在本次交付说明中单独列出。
