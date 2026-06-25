# 2026-06-25 小程序年卡详情内部鉴权放行修复

## 基本信息

- 日期：2026-06-25
- 分支：`uat`、`prod`
- 提交：见本次 git 提交
- 发布环境：待发布 `admin-config`
- 影响端：小程序、hkp-mp
- 变更类型：运行时修复 / 内部鉴权修复 / 无新增路径

## 背景

生产验证中，小程序年卡详情页调用 `GET /api/bff/members/annual-cards/{cardId}` 返回失败，页面 toast 显示 `/api/bff/members/annual-cards/AC202606251844... failed`。

生产日志确认：

- BFF 请求：`GET /api/bff/members/annual-cards/AC202606251844049726BA7C`
- BFF traceId：`006e69ea8c2c4f5f82104e3dbee4e789`
- BFF 转发：admin-config 内部接口 `GET /api/admin-config/mini-program/members/annual-cards/{cardId}?externalUserId=...`
- admin-config 返回：`401 ADMIN_AUTH_TOKEN_MISSING`

根因是 `hellokitty.admin.security.publicPaths` 在生产运行时被外部配置覆盖后，新补的小程序年卡内部只读路径没有进入实际白名单。BFF 已经完成小程序登录态校验，但转发 admin-config 内部只读接口时仍被控制台 JWT 过滤器拦截。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/members/annual-cards` | BFF 已登录，但内部转发可能被 admin-config 控制台鉴权拦截，返回 500 | BFF 登录态不变；admin-config 年卡内部只读列表路径固定放行控制台鉴权 | 无需改造 |
| GET | `/api/bff/members/annual-cards/{cardId}` | BFF 已登录，但内部转发可能被 admin-config 控制台鉴权拦截，返回 500 | BFF 登录态不变；admin-config 年卡内部只读详情路径固定放行控制台鉴权 | 无需改造 |
| GET | `/api/admin-config/mini-program/members/annual-cards/**` | 依赖运行时 `publicPaths` 配置，外部配置覆盖时可能漏放行 | `GET` 年卡内部只读路径在 Spring Security 和 JWT filter 两层硬编码放行；`POST/DELETE` 等写方法仍不放行 | 仅后端内部转发使用 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：
  - 小程序侧 `/api/bff/members/annual-cards/**` 仍为登录态接口。
  - BFF 到 admin-config 的内部年卡只读转发不要求控制台 `Authorization`。

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：不新增业务码。
- 行为修复：不再把内部 `ADMIN_AUTH_TOKEN_MISSING` 包成 BFF `INTERNAL_ERROR` 返回给小程序。

## 验证记录

- 环境：生产日志只读 + 本地测试
- 生产日志：
  - `GET /api/bff/members/annual-cards/AC202606251844049726BA7C`，traceId=`006e69ea8c2c4f5f82104e3dbee4e789`，BFF 返回 500。
  - admin-config 同 traceId 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- 生产库只读：问题卡 `AC202606251844049726BA7C` 已为当前微信会员资产，状态 `ACTIVE`，数据本身存在。
- 本地验证：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=AdminConsoleSecurityPropertiesTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests -Dcode.quality.skip=true compile`

## 发布说明

需要发布 `admin-config`。本次不触发 Jenkins 发布。
