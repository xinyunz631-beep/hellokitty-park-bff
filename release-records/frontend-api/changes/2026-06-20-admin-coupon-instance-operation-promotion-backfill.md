# 管理端券实例运营补 promotion 历史券资产行

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`07647bf fix(admin-config): 补偿历史券实例promotion资产运营`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin / 小程序 / hkp-mp
- 变更类型：行为修复 / 历史券运营补偿 / 无新增路径

## 变更摘要

后台运营历史 CRM 券实例时，如果 `promotion_member_coupon` 缺少同券资产行，后端现在会按 CRM 券实例和会员 `externalUserId` 先补齐 promotion 同源券资产，再重放本次冻结、解冻、延期、作废或人工退券返还动作，避免管理端已操作成功而小程序侧仍读到旧券状态。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| PATCH | `/api/admin-config/marketing/coupon-instances/{couponNo}/operation` | 先更新 CRM 券实例，再直接尝试更新 `promotion_member_coupon`；如果 promotion 缺行，会静默漏改 | 先更新 CRM 券实例；若 promotion 缺行且会员已具备 `externalUserId`，后端按 CRM 券实例补一条 `promotion_member_coupon` 后重放本次运营动作 | `hkp-admin` 请求体不变 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：无新增
- 数据行为：
  - 历史 CRM 券命中 `freeze/unfreeze/extend/void/refundReturn` 时，小程序券资产状态会尽量与后台本次运营动作同步
  - 如果会员不存在 `externalUserId`，这次补偿不会强行伪造 promotion 行，仍保持既有身份前置约束

## 前端改造

- 是否需要改造：否
- 改造点：无
- 兼容策略：
  - 管理端和小程序继续走现有接口
  - 这次是后端同源资产补偿，不增加前端字段和路径

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- UAT 外部探针：
  - 匿名 `GET /api/admin-config/marketing/coupon-instances?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `PATCH /api/admin-config/marketing/coupon-instances/CPN001/operation` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
- 备注：
  - 这次只补“promotion 缺行时的运营补偿”，不改券实例现有操作类型和前端入参形状
