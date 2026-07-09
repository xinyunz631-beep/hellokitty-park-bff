# 管理端领券活动礼品不再覆盖批次规则

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`50336cc fix(admin-config): 收口领券活动礼品批次规则边界`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin
- 变更类型：请求边界收紧 / legacy 字段忽略 / 无新增路径

## 变更摘要

`hkp-admin@d709add` 已把免费领券活动礼品项里默认覆盖批次规则的 `giftItems[].validityType=followBatch` 和 `giftItems[].effectType=immediate` 去掉。后端 `POST /api/admin-config/marketing/claim-activities` 现在同步收口：如果旧前端或手工请求继续带这些 legacy 字段，系统会直接忽略，不再把它们写成活动礼品事实。

这样普通券礼品只保留“引用哪个真实发券批次”和“活动自身配置多少库存、每次发几张、随机权重、图片和通知”这层语义；最终券实例的有效期和生效方式仍由发券批次和券模板快照解释。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/claim-activities` | 旧请求里如果继续带 `giftItems[].validityType/effectType/...`，后端会原样落入活动礼品记录 | 这组 legacy 批次规则覆盖字段会被直接忽略；活动礼品只保留批次引用和活动自身配置 | `hkp-admin@d709add` 已移除这组默认字段，不需要新增前端改造 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无
- 请求边界：
  - 普通券礼品仍使用 `giftObjectId` 指向真实发券批次
  - 后端会忽略 `giftItems[].validityType`
  - 后端会忽略 `giftItems[].effectType`
  - 后端会忽略 `giftItems[].validDaysAfterIssue`
  - 后端会忽略 `giftItems[].effectDelayHours`
  - 后端会忽略 `giftItems[].effectDelayDays`
  - 后端会忽略 `giftItems[].effectStartAt/effectEndAt`

## 响应变化

- 新增字段：无
- 删除字段：无
- 数据行为：
  - 返回的 `giftItems[]` 不再保留上述 legacy 批次规则覆盖字段
  - 券实例最终有效期、生效方式仍以 `giftObjectId` 对应的发券批次和券模板快照为准

## 前端改造

- 是否需要改造：否
- 改造点：
  - `hkp-admin@d709add` 已移除 `giftItems[]` 的默认批次规则覆盖字段
- 兼容策略：
  - 旧前端或手工请求继续带这组字段时，后端会直接忽略，不再把它们落库

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest#createClaimActivityIgnoresLegacyGiftBatchRuleFields,MarketingAdminRepositoryTest#createClaimActivityRejectsCouponPackageGift,MarketingAdminRepositoryTest#createClaimActivityRejectsMissingPlacement -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- UAT 外部探针：
  - 匿名 `GET /api/admin-config/marketing/claim-activities?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/claim-activities` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`

## 备注

- 这轮只收口普通券礼品对批次规则的覆盖边界，不新增路径，也不改变领券活动状态流。
- `giftType=couponPackage` 仍继续保持阻断，等 `packageBatchId/packageItemsSnapshot[]` 真正补齐后再开放。
