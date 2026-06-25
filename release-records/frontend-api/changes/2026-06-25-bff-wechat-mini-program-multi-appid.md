# BFF 微信小程序登录支持多 appId 凭证

日期：2026-06-25

## 背景

- 生产一套 BFF 环境需要同时支持 UAT 小程序和生产小程序登录。
- 旧配置只有单套 `WECHAT_MINI_APP_ID/WECHAT_MINI_APP_SECRET`，无法由服务端运行配置在 UAT 小程序和生产小程序之间切换默认凭证。

## 本次修复

| 接口 | 修复前 | 修复后 |
| --- | --- | --- |
| `POST /api/bff/auth/mini-program/login` | 微信登录只使用单套 `app-id/app-secret`；默认凭证只能靠改旧字段完成 | 微信登录默认按 Nacos `active-app` 选择 `uat/prod` 凭证；未配置 `active-app` 时兼容旧默认 `app-id/app-secret`；未知显式 `appId` 返回 `MINI_PROGRAM_WECHAT_APP_NOT_CONFIGURED` |
| `POST /api/bff/auth/mini-program/phone/authorize` | 微信手机号授权获取 `stable_token` 使用单缓存和单 secret | 手机号授权沿用当前登录 token 内的 `appId` 选择 secret；`stable_token` 缓存按 `appId` 隔离 |

## 后端落点

- `hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/security/MiniProgramSecurityProperties.java`
- `hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/miniprogram/DefaultMiniProgramIdentityClient.java`
- `hellokitty-park-bff-service/src/main/resources/application.yml`
- `hellokitty-park-bff-service/src/test/java/com/example/hellokitty/bff/miniprogram/DefaultMiniProgramIdentityClientTest.java`

## 前端影响

- 小程序端调用 `POST /api/bff/auth/mini-program/login` 不需要为了环境切换传 `appId`；后端通过 Nacos 开关选择默认凭证。
- `hellokitty.security.mini-program.wechat.active-app=uat` 时默认走 UAT 小程序；配置为 `prod` 时默认走生产小程序。
- 旧单小程序场景仍可不配置 `active-app`，后端使用默认 `hellokitty.security.mini-program.wechat.app-id/app-secret`。
- 传入未配置的微信 `appId` 会稳定返回业务错误 `MINI_PROGRAM_WECHAT_APP_NOT_CONFIGURED`，不会回退默认 secret。
- 手机号授权接口请求体不新增字段，后端从当前登录态里的 `appId` 选择同一套微信凭证。

## 运行配置

- 保留旧字段：`hellokitty.security.mini-program.wechat.app-id`、`hellokitty.security.mini-program.wechat.app-secret`。
- 新增默认开关：`hellokitty.security.mini-program.wechat.active-app`，取值使用 `apps[].name`，当前约定 `uat` 或 `prod`。
- 新增可选字段：`hellokitty.security.mini-program.wechat.apps[].name`、`hellokitty.security.mini-program.wechat.apps[].app-id`、`hellokitty.security.mini-program.wechat.apps[].app-secret`。
- 也兼容映射形式：`hellokitty.security.mini-program.wechat.credentials.<appId>=<appSecret>`。
- 真实 `appSecret` 只放 Nacos 或环境变量，不写入 git。

## 验证

- `mvn -pl hellokitty-park-bff-service -am -Dtest=DefaultMiniProgramIdentityClientTest -Dsurefire.failIfNoSpecifiedTests=false clean test`
  - `DefaultMiniProgramIdentityClientTest` 覆盖默认单套兼容、`active-app=uat`、`active-app=prod`、未知 active-app、显式 appId 兼容、未知 appId 和 access token 按 appId 隔离。
- `mvn -pl hellokitty-park-bff-service -am test`
  - BFF reactor 全量测试通过，39 个测试，0 failure，0 error。
