# 管理端单会员发券 `issueItems[]` 数量不再重复累乘

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`572589e fix(admin-config): 修复单会员发券数量重复累乘`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin
- 变更类型：行为修复 / 请求字段兼容补齐 / 无新增路径

## 变更摘要

管理端会员券资产“给会员发券”入口在 `hkp-admin@7855059` 开始和定向发券任务一样提交普通券 `issueItems[0]`。  
后端原来在 `grantMemberCouponAsset(...)` 里会同时读取顶层 `sendNumber/quantity/count`，再把 `issueItems[0].sendNumber/quantity/count` 乘一次，导致即时发券张数被重复累乘。

这次修复后：

- `POST /api/admin-config/marketing/member-coupon-assets/{memberNo}/grant` 继续兼容普通优惠券 `issueItems[]`
- 如果内容项自己已经带了 `sendNumber/quantity/count`
- 后端按内容项数量发券，不再叠乘顶层数量
- 旧前端如果不传 `issueItems[]`，仍按顶层 `sendNumber/quantity/count` 兜底

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/member-coupon-assets/{memberNo}/grant` | 提交普通券 `issueItems[]` 且顶层也带 `sendNumber` 时，会把数量重复累乘，例如 2 张发成 4 张 | 普通券 `issueItems[]` 已带数量时，后端直接按内容项数量发券；只有内容项没带数量时，才回退顶层 `sendNumber/quantity/count` | `hkp-admin` 保持当前提交结构即可，不需要再删顶层兼容字段 |

## 请求变化

- 无新增路径
- 无新增必填字段
- 继续兼容：
  - 顶层 `couponTemplateId/templateId`
  - 顶层 `batchId`
  - 顶层 `sendNumber/quantity/count`
  - `issueItems[].couponTemplateId/templateId`
  - `issueItems[].couponBatchId/batchId`
  - `issueItems[].sendNumber/quantity/count`

## 响应变化

- 无新增字段
- 行为修正：
  - `successCount` 与真实发券张数一致
  - `couponNos[]` 数量与前端输入张数一致
  - 不再因为顶层和内容项同时存在数量字段而多发券

## 前端改造

- 是否需要改造：否
- 原因：
  - 当前 `hkp-admin` 提交普通券 `issueItems[]` 的结构可以直接保留
  - 顶层兼容字段继续保留给旧链路和后端回退使用

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest#grantMemberCouponAssetIssueItemsDoesNotDoubleCountQuantity -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
  - 部署脚本内 `127.0.0.1:8086/actuator/health` -> `{"groups":["liveness","readiness"],"status":"UP"}`
- UAT 外部探针：
  - 匿名 `GET /api/admin-config/marketing/member-coupon-assets?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/member-coupon-assets/MBR-SMOKE/grant` -> `401 ADMIN_AUTH_TOKEN_MISSING`

## 备注

- 这次修复的是单会员即时发券数量计算，不影响定向发券任务执行时 `issueItems[]` 的内容项数量展开逻辑。
