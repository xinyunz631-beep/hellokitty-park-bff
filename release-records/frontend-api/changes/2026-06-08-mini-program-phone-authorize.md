# 小程序授权手机号 API

## 基本信息

- 日期：2026-06-08
- 分支：`uat`
- 运行提交：`30d37b1 feat(bff): 新增小程序授权手机号`
- 发布环境：UAT
- 影响端：小程序
- 变更类型：新增接口 / 鉴权 / 会员资料写入

## 变更摘要

新增统一的小程序授权手机号接口，微信和支付宝共用一个 BFF Path。前端只提交官方授权凭证，后端向微信换取手机号或解密支付宝手机号，并把手机号写入当前登录会员资料 `phone`。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/bff/auth/mini-program/phone/authorize` | 无统一授权手机号接口，需要前端或业务页自行处理手机号 | 当前登录用户可用微信/支付宝授权凭证换取手机号，后端写入 `CrmMemberProfileView.phone` 并返回最新会员资料 | 小程序授权手机号后调用该接口；不再把明文手机号作为绑定依据提交 |

## 请求变化

- 新增请求体：`MiniProgramPhoneAuthorizeRequest`
- 字段：
  - `code`：微信必填，来自微信 `getPhoneNumber` 返回的动态 code。
  - `response`：支付宝必填，来自支付宝 `my.getPhoneNumber` 返回的 `res.response`，可以是完整报文 JSON，也可以是拆出的 `response` 密文。
  - `encryptedData`：支付宝密文兼容字段，与 `response` 二选一。
  - `sign`：支付宝可选签名；如 `res.response` 是完整报文 JSON 可不单独传，配置支付宝公钥后后端验签。
  - `signType`：支付宝可选签名类型，不传默认 `RSA2`。
- Header/鉴权变化：
  - 本接口为登录后接口，必须携带 `Authorization: Bearer <accessToken>`。
  - 本接口是 `POST`，必须携带 BFF 签名头。
  - 登录和刷新接口仍保持公开，不需要签名。

## 响应变化

- 新增响应体：`MiniProgramPhoneAuthorizeResponse`
- 字段：
  - `platform`
  - `phoneNumber`
  - `purePhoneNumber`
  - `countryCode`
  - `profile`
- 成功后 `profile.phone` 已写入当前登录会员资料；微信优先写 `purePhoneNumber`，支付宝写解密后的手机号。
- 新增业务码/错误码：
  - `MINI_PROGRAM_WECHAT_PHONE_CODE_REQUIRED`
  - `MINI_PROGRAM_WECHAT_TOKEN_REQUEST_INVALID`
  - `MINI_PROGRAM_WECHAT_PHONE_REQUEST_INVALID`
  - `MINI_PROGRAM_WECHAT_TOKEN_HTTP_ERROR`
  - `MINI_PROGRAM_WECHAT_PHONE_HTTP_ERROR`
  - `MINI_PROGRAM_WECHAT_TOKEN_FAILED`
  - `MINI_PROGRAM_WECHAT_PHONE_FAILED`
  - `MINI_PROGRAM_WECHAT_PHONE_MISSING`
  - `MINI_PROGRAM_ALIPAY_PHONE_RESPONSE_REQUIRED`
  - `MINI_PROGRAM_ALIPAY_PHONE_SIGN_INVALID`
  - `MINI_PROGRAM_ALIPAY_PHONE_SIGN_FAILED`
  - `MINI_PROGRAM_ALIPAY_PHONE_DECRYPT_FAILED`
  - `MINI_PROGRAM_ALIPAY_PHONE_MISSING`
  - `MINI_PROGRAM_PHONE_MISSING`

## 前端改造

- 是否需要改造：需要。
- 改造点：
  - 微信：授权手机号事件拿到 `code` 后立即调用本接口。
  - 支付宝：`my.getPhoneNumber` 成功后把 `res.response` 原样作为 `response` 提交；如果前端已拆出 `response/sign/signType`，也可以分别透传。
  - 本接口需要按 BFF 写接口规则计算签名，`REQUEST_URI` 使用 BFF 实际 Path。
  - 绑定成功后直接使用响应里的 `profile` 刷新会员资料页。
- 兼容策略：
  - 不影响已有登录、刷新、会员资料保存、老会员绑定接口。
  - 老会员绑定 `POST /api/bff/crm/legacy-bind` 仍保留，手机号授权只负责写当前会员资料手机号。

## 验证记录

- 环境：本地
- 请求：`mvn -q -pl hellokitty-park-bff-service -am test`
- 结果：通过
- 环境：UAT
- 发布：Jenkins job shell fallback，`hellokitty-park-deploy`，分支 `uat`，模块 `bff`，运行提交 `30d37b1`。本地 Jenkins Web/API 凭据缺失，fallback 执行 Jenkins job 配置内维护的 shell 脚本；该方式没有正常 Jenkins Web build number/build URL。
- 请求：`GET https://hellokitty-uat.yoursite.xin/bff/actuator/health`
- 结果：`200 UP`，`X-Trace-Id=046efe698a8e46149e28f143af7e43dc`
- 请求：匿名 `POST https://hellokitty-uat.yoursite.xin/api/bff/auth/mini-program/phone/authorize`
- 结果：`401 AUTH_TOKEN_MISSING`，证明新路由已挂载并受登录态保护，`X-Trace-Id=6ec2212f431c45a1aab6050ee98d78f5`
- 请求：`POST https://hellokitty-uat.yoursite.xin/api/bff/auth/refresh`，body `{"refreshToken":"definitely-invalid-refresh-token"}`
- 结果：`400 AUTH_REFRESH_TOKEN_INVALID`，证明 BFF 和 Redis 登录态读取路径正常，`X-Trace-Id=a310e7b9d87e44dea189d60f48c00519`
