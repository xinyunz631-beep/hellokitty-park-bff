# 管理端券模板规则状态输入边界收紧

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`cc230b7 fix(admin-config): 收紧券模板规则状态输入`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin
- 变更类型：请求边界收紧 / 无新增路径

## 变更摘要

管理端保存优惠券模板时，后端不再接收 `issueRules[].status` 这类规则级状态输入，券模板规则状态事实不再允许由前端伪传。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/coupons` | `issueRules[].status` 会被原样写入模板 payload | `issueRules[].status` 被后端忽略，不再写入事实 | `hkp-admin` 无需再传规则级状态字段 |
| PUT | `/api/admin-config/marketing/coupons/{id}` | `issueRules[].status` 会随编辑请求继续落库 | `issueRules[].status` 被后端忽略，不再覆盖已有模板规则事实 | 编辑模板时继续只提交规则配置本身 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无
- 请求边界：
  - 后端现在忽略 `issueRules[].status`

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：无新增
- 数据行为：
  - 新建或编辑券模板后，返回的 `issueRules` 不再包含前端伪传的 `status`

## 前端改造

- 是否需要改造：否
- 改造点：
  - `hkp-admin@13ae785` 已经从 `MarketingCouponTemplatePayload` 去掉规则级 `status` 输入
- 兼容策略：
  - 如果旧前端仍误传 `issueRules[].status`，后端直接忽略，不报错、不落库

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- UAT 外部探针：
  - 匿名 `GET /api/admin-config/marketing/coupons?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/coupons` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
- 备注：
  - 这次只收紧 `issueRules[].status` 写入边界，不改变顶层 `publishStatus` 现有语义
