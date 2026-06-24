# BFF CMS 资源位接口收紧鉴权

## 基本信息

- 日期：2026-06-06
- 分支：`uat`
- 提交：`c06ca8f fix(bff): 收紧CMS资源接口鉴权`
- 发布环境：UAT
- 影响端：小程序
- 变更类型：鉴权变更

## 变更摘要

`/api/bff/cms/**` 从匿名访问调整为必须登录访问，避免 CMS 资源位接口在没有 Token 的情况下直接返回数据。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/cms/resources` | 无 Token 可访问 | 必须带 `Authorization: Bearer <accessToken>` | 已登录页面按现有登录态调用；未登录调用会返回 401 |
| GET | `/api/bff/cms/resources/{slotCode}` | 无 Token 可访问 | 必须带 `Authorization: Bearer <accessToken>` | 已登录页面按现有登录态调用；未登录调用会返回 401 |

## 不变接口

`GET /api/bff/purchase/resources` 仍然在匿名白名单中，可继续作为购票页公开资源位接口使用。

## Header 规则

- 必传：`Authorization: Bearer <accessToken>`
- 可选：`X-Trace-Id`
- 不需要：`X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature`，因为这两个接口是 GET。

## 前端改造

- 已登录态页面：通常不需要改造，确保请求拦截器会自动带上 `Authorization`。
- 未登录态页面：不要直接调用 `/api/bff/cms/**`；如需匿名资源位，使用 `GET /api/bff/purchase/resources`。

## 验证记录

- UAT 外部基础地址：`https://hellokitty-uat.yoursite.xin/bff`
- 无 Token 请求：`GET /api/bff/cms/resources`
- 结果：`401 AUTH_TOKEN_MISSING`
- 健康检查：`GET /actuator/health` 返回 `200 UP`
- 回归确认：`GET /api/bff/purchase/resources` 无 Token 仍返回 `200 OK`

## 涉及文件

- `hellokitty-park-bff-service/src/main/resources/application.yml`
- `hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/security/MiniProgramSecurityProperties.java`
