# BFF 微信手机号授权请求体修复

## 基本信息

- 日期：2026-06-10
- 分支：`uat`
- 运行提交：`00015e6 fix(bff): 修复微信手机号授权请求体`
- 发布环境：UAT 已发布
- 影响端：小程序
- 变更类型：错误码变更 / 行为修复

## 变更摘要

修复 BFF 请求微信 `stable_token` 和手机号接口时可能被微信返回 `412 Precondition Failed: [no body]` 的问题。接口 Path、请求体和成功响应不变，前端继续按原契约提交微信 `getPhoneNumber` 返回的动态 `code`。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/bff/auth/mini-program/phone/authorize` | BFF 调微信 JSON POST 可能缺少显式 `Content-Length`，微信可返回 412 | BFF 用字符串 JSON 请求体并显式设置 `Content-Length`，上游 HTTP 错误映射为稳定业务码 | 不需要改 Header；确认提交的是手机号授权事件里的 `event.detail.code` |

## 请求变化

- 新增字段：无。
- 删除字段：无。
- 必填变化：无，微信仍必填 `code`。
- Header/鉴权变化：无，仍需 `Authorization: Bearer <accessToken>` 和 BFF 写接口签名头。

## 响应变化

- 新增字段：无。
- 删除字段：无。
- 业务码/错误码：
  - `MINI_PROGRAM_WECHAT_TOKEN_REQUEST_INVALID`：BFF 生成微信 `stable_token` JSON 请求体失败。
  - `MINI_PROGRAM_WECHAT_PHONE_REQUEST_INVALID`：BFF 生成微信手机号 JSON 请求体失败。
  - `MINI_PROGRAM_WECHAT_TOKEN_HTTP_ERROR`：微信 `stable_token` HTTP 请求失败，例如上游返回 412。
  - `MINI_PROGRAM_WECHAT_PHONE_HTTP_ERROR`：微信手机号接口 HTTP 请求失败。
- 数据行为：手机号授权成功后仍写入当前登录会员资料 `phone`，失败时不写会员资料。

## 前端改造

- 是否需要改造：通常不需要。
- 改造点：排查失败时确认请求体为 `{"code":"<wx.getPhoneNumber event.detail.code>"}`，不要传 `wx.login` 的 code，也不要复用旧的一次性 code。
- 兼容策略：接口 Path、鉴权、签名、成功响应均保持不变。

## 验证记录

- 环境：本地。
- 请求：`mvn -q -Dtest=DefaultMiniProgramIdentityClientTest -Dsurefire.failIfNoSpecifiedTests=false -pl hellokitty-park-bff-service -am test`
- 结果：通过，覆盖 BFF 请求微信 `stable_token` 和手机号接口时会发送非空 JSON body，并显式设置 `Content-Length`。
- 请求：`mvn -q -DskipTests -pl hellokitty-park-bff-service -am compile`
- 结果：通过。
- 环境：UAT。
- 发布：服务器侧 Jenkins job shell fallback，分支 `uat`，模块 `bff`，运行提交 `00015e6`。本地 Jenkins Web/API 凭据缺失，fallback 执行 Jenkins job 配置内维护的 shell 脚本；该方式没有正常 Jenkins Web build number/build URL。
- 请求：`GET https://hellokitty-uat.yoursite.xin/bff/actuator/health`
- 结果：`200 UP`，`X-Trace-Id=a9bdb678547543d8859091e021065e9d`。
- 请求：匿名 `POST https://hellokitty-uat.yoursite.xin/api/bff/auth/mini-program/phone/authorize`，body `{"code":"codex-invalid-phone-code"}`
- 结果：`401 AUTH_TOKEN_MISSING`，证明 UAT 新路由仍受登录态保护，`X-Trace-Id=9abb5d796c9e4b398bc80c7c0573904f`。
- 请求：`POST https://hellokitty-uat.yoursite.xin/api/bff/auth/refresh`，body `{"refreshToken":"definitely-invalid-refresh-token"}`
- 结果：`400 AUTH_REFRESH_TOKEN_INVALID`，证明 BFF 和登录态读取路径正常，`X-Trace-Id=5c585a3590594a06ae3b4b47561811ef`。
- 备注：UAT 完整成功授权需要前端提供新的微信手机号一次性 code、有效 BFF 登录态和写接口签名；后端已通过单测覆盖微信上游请求 `Content-Length` 修复。
