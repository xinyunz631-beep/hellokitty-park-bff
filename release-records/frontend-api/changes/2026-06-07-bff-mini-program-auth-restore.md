# BFF 小程序接口恢复统一鉴权

## 背景

小程序 BFF 业务接口恢复统一登录校验，避免购票、CMS 广告等接口在未登录状态下直接返回业务数据。

## 变更范围

| 方法 | Path | 调整前 | 调整后 | 前端影响 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/purchase/menus` | 公开 | 登录 | 请求必须携带 `Authorization: Bearer <accessToken>` |
| GET | `/api/bff/purchase/menus/{menuNo}` | 公开 | 登录 | 请求必须携带 `Authorization: Bearer <accessToken>` |
| GET | `/api/bff/purchase/resources` | 公开 | 登录 | 请求必须携带 `Authorization: Bearer <accessToken>` |
| GET | `/api/bff/content/mini-program/ads` | 公开 | 登录 | 请求必须携带 `Authorization: Bearer <accessToken>` |
| GET | `/api/bff/content/mini-program/ads/{id}` | 公开 | 登录 | 请求必须携带 `Authorization: Bearer <accessToken>` |

## 鉴权和签名

- `POST /api/bff/auth/mini-program/login` 和 `POST /api/bff/auth/refresh` 仍为公开接口。
- 其他 `/api/bff/**` 小程序业务接口均需要 BFF 登录态。
- `GET` 接口只校验 `Authorization`，不需要签名 Header。
- `POST`、`PUT`、`PATCH`、`DELETE` 继续校验 `Authorization` 和 `X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature`。
- 匿名请求预期返回 HTTP 401，业务码 `AUTH_TOKEN_MISSING`。

## 前端动作

- 小程序请求拦截器需要确保购票、CMS 广告、CRM、订单、支付等所有 BFF 业务请求都带上 `Authorization: Bearer <accessToken>`。
- 未登录进入需要业务数据的页面时，先完成小程序登录，再发起 BFF 请求。
- 收到 `401 AUTH_TOKEN_MISSING` 时清理无效登录态并重新登录。

## 验证

- 本地编译：`mvn -q -DskipTests -pl hellokitty-park-bff-service -am clean package` 通过。
- 本地鉴权边界：`JwtAuthenticationFilterTest` 通过，确认匿名访问 `/api/bff/purchase/menus`、`/api/bff/purchase/resources`、`/api/bff/content/mini-program/ads`、`/api/bff/content/mini-program/ads/{id}` 返回 `401 AUTH_TOKEN_MISSING`，登录/刷新接口仍保持公开。
- 本地 HTTP 启动：未执行完成，本机 `127.0.0.1:6379` Redis 未运行，BFF 启动会在 Redisson 初始化阶段失败。
- UAT 发布：已通过服务器侧 Jenkins job shell fallback 发布 `uat` 分支 BFF 模块，提交 `936aa38`；该 fallback 执行 Jenkins job 配置里的 shell，但不会产生标准 Jenkins Web build 记录。
- UAT 健康检查：`GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 HTTP 200，`status=UP`。
- UAT 公开接口回归：`POST https://hellokitty-uat.yoursite.xin/bff/api/bff/auth/refresh` 使用无效 refreshToken 返回 HTTP 400，业务码 `AUTH_REFRESH_TOKEN_INVALID`。
- UAT 鉴权边界：匿名访问 `GET https://hellokitty-uat.yoursite.xin/bff/api/bff/purchase/menus?sceneType=TICKET` 返回 HTTP 401，业务码 `AUTH_TOKEN_MISSING`。
- UAT 鉴权边界：匿名访问 `GET https://hellokitty-uat.yoursite.xin/bff/api/bff/content/mini-program/ads?pagecode=index` 返回 HTTP 401，业务码 `AUTH_TOKEN_MISSING`。
