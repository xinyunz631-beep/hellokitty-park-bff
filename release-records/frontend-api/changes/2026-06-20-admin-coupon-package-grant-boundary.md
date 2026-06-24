# 管理端券包赠送请求边界收紧

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`ff11326 fix(admin-config): 收紧券包赠送规则边界`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin
- 变更类型：请求边界收紧 / 行为修复 / 无新增路径

## 变更摘要

管理端券包赠送弹窗已移除可编辑包内券规则，后端 `POST /api/admin-config/marketing/coupon-packages/{id}/grant` 现在也同步收紧：请求里的 `items`、`packageItems`、`couponItems` 不再参与赠送逻辑，包内券实例只从券包模板真实 `packageItems` 读取。

如果券包模板未配置任何包内券，后端会直接返回稳定业务错误 `ADMIN_MARKETING_COUPON_PACKAGE_ITEMS_REQUIRED`，不再回退请求体里的临时券规则兜底。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/coupon-packages/{id}/grant` | 后端仍会读取请求里的 `items/packageItems/couponItems` 兜底生成券实例 | 后端忽略这三类字段，只按券包模板里的 `packageItems` 生成券实例；券包未配置包内券时返回 `ADMIN_MARKETING_COUPON_PACKAGE_ITEMS_REQUIRED` | `hkp-admin@727f32e` 已删除赠送弹窗里的 `items[]` 提交 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无
- 请求边界：
  - 后端现在忽略 `items`
  - 后端现在忽略 `packageItems`
  - 后端现在忽略 `couponItems`

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：
  - 新增稳定业务错误 `ADMIN_MARKETING_COUPON_PACKAGE_ITEMS_REQUIRED`
- 数据行为：
  - 包内券实例来源固定为券包模板事实源
  - 赠送请求不再能通过临时 `items[]` 改写券模板、批次或数量

## 前端改造

- 是否需要改造：否
- 改造点：
  - `hkp-admin@727f32e` 已移除赠送弹窗里的 `items[]`
- 兼容策略：
  - 旧前端如果仍误传 `items/packageItems/couponItems`，后端直接忽略，不报错、不落库

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- UAT 外部探针：
  - 匿名 `GET /api/admin-config/marketing/coupon-packages?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/coupon-packages/package-smoke/grant` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`

## 备注

- 这次只收紧券包赠送请求边界，不改券包模板、券包批次、会员券包实例和小程序券资产的现有路径。
