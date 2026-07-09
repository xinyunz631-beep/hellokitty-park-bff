# 管理端领券活动券包假礼品阻断

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`bafcb83 fix(admin-config): 阻断领券活动券包假礼品`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin
- 变更类型：请求语义收紧 / 假活动阻断 / 无新增路径

## 变更摘要

管理端前端已在领券活动创建提交前阻断 `giftType=couponPackage`。后端 `POST /api/admin-config/marketing/claim-activities` 现在也同步收紧：如果请求里的 `giftItems[]` 包含 `giftType=couponPackage`，后端直接返回稳定业务错误 `ADMIN_MARKETING_CLAIM_ACTIVITY_COUPON_PACKAGE_UNSUPPORTED`。

当前原因很明确：现有领券活动礼品只支持普通优惠券批次礼品；券包礼品仍缺少券包批次选择、包内券快照和库存校验。服务端不再接受这种只选券包模板、没有券包批次事实源的假礼品配置。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/claim-activities` | 后端会接受 `giftItems[].giftType=couponPackage` 并把其保存成活动快照 | 后端发现 `giftType=couponPackage` 时直接返回 `ADMIN_MARKETING_CLAIM_ACTIVITY_COUPON_PACKAGE_UNSUPPORTED`，不再保存假活动 | `hkp-admin@f29c28a` 已在提交前阻断券包礼品，提示先使用优惠券批次礼品 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无
- 请求语义：
  - 当前版本只支持普通优惠券批次礼品
  - 券包礼品必须等后续补齐券包批次和包内券快照后再开放

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：
  - 新增稳定业务错误 `ADMIN_MARKETING_CLAIM_ACTIVITY_COUPON_PACKAGE_UNSUPPORTED`
- 数据行为：
  - 命中该错误时，后端不会创建领券活动记录

## 前端改造

- 是否需要改造：否
- 改造点：
  - `hkp-admin@f29c28a` 已在页面提交前阻断 `giftType=couponPackage`
- 兼容策略：
  - 旧前端或手工请求如果继续提交券包礼品，后端直接报稳定业务错误，不再静默保存

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- UAT 外部探针：
  - 匿名 `GET /api/admin-config/marketing/claim-activities?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/claim-activities` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`

## 备注

- 这次只补服务端门禁，不实现券包礼品完整闭环。
- 真正开放券包礼品前，后端还需要补：
  - `packageBatchId`
  - `packageItemsSnapshot[]`
  - 券包批次库存校验
  - 小程序领取后的同源 `packageNo/couponNo` 证据
