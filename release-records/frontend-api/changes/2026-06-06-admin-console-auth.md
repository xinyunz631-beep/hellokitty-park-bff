# 管理后台控制台鉴权流程新增

## 基本信息

- 日期：2026-06-06
- 影响端：后端管理平台
- 变更类型：鉴权变更 / 新增接口
- 提交：
  - `5e4cb92 feat(admin-config): 新增控制台鉴权流程`
- 来源模块：`hellokitty-park-admin-config-service`
- 来源代码：
  - `src/main/java/com/example/hellokitty/adminconfig/controller/AdminConsoleAuthController.java`
  - `src/main/java/com/example/hellokitty/adminconfig/security`

## 变更摘要

`admin-config` 服务新增控制台登录态，`/api/admin-config/**` 默认要求后台账号登录后携带 `Authorization: Bearer <accessToken>`。登录态使用服务侧 JWT accessToken + Redis refreshToken/黑名单；登出后 accessToken 会立即进入黑名单。

账号权限管理接口还会读取 `admin_access_permission` 中 `permissionType=API` 的定义：当 `apiMethod/apiPath` 匹配当前请求时，非超级管理员必须通过角色拥有对应 API 权限，否则返回 403。

## 新增接口

| 方法 | Path | 鉴权 | 请求 | 响应 | 前端动作 |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/admin-config/auth/login` | 公开 | `AdminConsoleLoginRequest` | `AdminConsoleTokenResponse` | 登录页调用，保存 `accessToken`、`refreshToken` 和 `user` |
| POST | `/api/admin-config/auth/refresh` | 公开 | `AdminConsoleRefreshRequest` | `AdminConsoleTokenResponse` | accessToken 临近过期或收到过期错误后调用，轮换本地令牌 |
| POST | `/api/admin-config/auth/logout` | 登录 | `AdminConsoleLogoutRequest?` | `null` | 退出登录时调用，随后清理本地登录态 |
| GET | `/api/admin-config/auth/me` | 登录 | 无 | `AdminAccessAccountPermissionView` | 刷新页面或恢复会话时拉当前账号权限 |

## 鉴权变化

| 范围 | 变更前 | 变更后 | 前端影响 |
| --- | --- | --- | --- |
| `/api/admin-config/access/**` | 8086 直连可匿名访问 | 必须携带控制台 Bearer token；有匹配 API 权限时继续校验角色授权 | 账号、角色、权限页面必须先登录并带 Header |
| `/api/admin-config/cms/**`、`/purchase/**`、`/crm/**`、`/promotion/**` | 8086 直连可匿名访问 | 必须携带控制台 Bearer token | 管理端配置页面统一走登录态请求拦截器 |
| `/api/admin-config/auth/login`、`/api/admin-config/auth/refresh` | 无 | 公开 | 登录和刷新无需 Header |
| `/actuator/health`、Swagger 文档 | 无 | 公开 | 无 |

## 前端必须处理

- 请求拦截器为所有管理端保护接口添加 `Authorization: Bearer <accessToken>`。
- 登录返回的 `user.permissions` 用于菜单、按钮、API 权限控制；超级管理员可展示全部管理能力。
- 收到 `401 ADMIN_AUTH_TOKEN_EXPIRED` 或 `401 ADMIN_AUTH_TOKEN_INVALID` 时，优先尝试 refresh；refresh 失败后跳登录页。
- 收到 `401 ADMIN_AUTH_TOKEN_MISSING`、`401 ADMIN_AUTH_TOKEN_LOGGED_OUT`、`401 ADMIN_AUTH_ACCOUNT_DISABLED`、`401 ADMIN_AUTH_ACCOUNT_NOT_FOUND` 时清理本地会话。
- 收到 `403 ADMIN_AUTH_ACCESS_DENIED` 时提示无权限，不要继续重试。
- 控制台接口不需要小程序 BFF 的签名 Header。

## 主要错误码

| HTTP | code | 说明 |
| --- | --- | --- |
| 401 | `ADMIN_AUTH_TOKEN_MISSING` | 缺少 `Authorization: Bearer <accessToken>` |
| 401 | `ADMIN_AUTH_TOKEN_INVALID` | accessToken 格式、签名或内容不正确 |
| 401 | `ADMIN_AUTH_TOKEN_EXPIRED` | accessToken 已过期 |
| 401 | `ADMIN_AUTH_TOKEN_LOGGED_OUT` | accessToken 已登出失效 |
| 401 | `ADMIN_AUTH_LOGIN_FAILED` | 用户名或密码错误 |
| 401 | `ADMIN_AUTH_ACCOUNT_DISABLED` | 账号不是 `ENABLED` 状态 |
| 401 | `ADMIN_AUTH_REFRESH_TOKEN_INVALID` | refreshToken 无效或已过期 |
| 401 | `ADMIN_AUTH_REFRESH_TOKEN_EXPIRED` | refreshToken 已过期 |
| 403 | `ADMIN_AUTH_ACCESS_DENIED` | 角色未拥有匹配 API 权限 |

## UAT 验证

- 发布时间：2026-06-06 14:55
- 部署模块：`admin-config`
- UAT 健康检查：`GET http://47.99.149.184:8086/actuator/health` 返回 `200 UP`
- 匿名访问：`GET http://47.99.149.184:8086/api/admin-config/access/roles` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
- 超级管理员临时账号登录：`POST http://47.99.149.184:8086/api/admin-config/auth/login` 返回 `200 OK`，响应包含 `accessToken` 和 `refreshToken`
- 带超级管理员 token 访问：`GET http://47.99.149.184:8086/api/admin-config/access/roles` 返回 `200 OK`
- 当前用户：`GET http://47.99.149.184:8086/api/admin-config/auth/me` 返回 `200 OK`，包含 1 个角色和 23 个权限资源
- 登出：`POST http://47.99.149.184:8086/api/admin-config/auth/logout` 返回 `200 OK`
- 登出后复用旧 token：`GET http://47.99.149.184:8086/api/admin-config/access/roles` 返回 `401 ADMIN_AUTH_TOKEN_LOGGED_OUT`
- 无角色临时账号登录后访问：`GET http://47.99.149.184:8086/api/admin-config/access/roles` 返回 `403 ADMIN_AUTH_ACCESS_DENIED`
- 验证用临时账号均已软删除，账号角色关系已清理
